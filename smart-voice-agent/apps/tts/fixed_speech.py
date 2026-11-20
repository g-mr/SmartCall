"""Short, fixed closing speech shared between the agent's call processes."""

import asyncio
import hmac
import json
import os
import tempfile
import time
import wave
from collections.abc import AsyncGenerator, AsyncIterable, Callable
from contextlib import aclosing, suppress
from pathlib import Path

from livekit import rtc
from pydantic import SecretStr

from ..logging_utils import logger
from ..session_contract import ModelConfig

_MAX_TEXT_CHARS = 120
_MAX_BYTES = 1024 * 1024
_MAX_SECONDS = 12
_MAX_ENTRIES = 64
_TTL_SECONDS = 86400
_FrameStream = AsyncGenerator[rtc.AudioFrame, None]
_Pcm = tuple[int, int, bytes]


class ClosingSpeechCache:
    def __init__(self, model: ModelConfig, *, transliterate: bool, secret: str, directory: Path | None = None):
        def encode_secret(value: object) -> str:
            if not isinstance(value, SecretStr):
                raise TypeError(type(value).__name__)
            return value.get_secret_value()

        settings = json.dumps([model.model_dump(), transliterate], sort_keys=True, default=encode_secret)
        self._scope = hmac.digest(secret.encode(), settings.encode(), "sha256")
        user = os.getuid() if hasattr(os, "getuid") else os.getpid()
        self._directory = directory or Path(tempfile.gettempdir()) / f"smartcall-closing-v1-{user}"

    async def stream(self, text: str, source: AsyncIterable[str], synthesize: Callable[[], _FrameStream]) -> _FrameStream:
        path = None
        if 0 < len(text) <= _MAX_TEXT_CHARS:
            key = hmac.digest(self._scope, text.encode(), "sha256").hex()
            path = self._directory / (key + ".wav")
            cached = await asyncio.to_thread(self._read, path)
            if cached is not None:
                async for _ in source:
                    pass  # Keep the SDK's text and transcription paths draining normally.
                logger.info("【结束语】命中同音色音频缓存")
                rate, channels, pcm = cached
                width = 2 * channels
                step = max(1, rate // 50) * width
                for offset in range(0, len(pcm), step):
                    chunk = pcm[offset:offset + step]
                    yield rtc.AudioFrame(chunk, rate, channels, len(chunk) // width)
                return

        data = bytearray()
        fmt = None
        async with aclosing(synthesize()) as frames:
            async for frame in frames:
                if path is not None:
                    current = frame.sample_rate, frame.num_channels
                    fmt = fmt or current
                    if (current != fmt or len(data) + frame.data.nbytes
                            > min(_MAX_BYTES, fmt[0] * fmt[1] * 2 * _MAX_SECONDS)):
                        path = None  # Keep playing through the regular path.
                    else:
                        data.extend(frame.data.cast("B"))
                yield frame
        if path is not None and fmt is not None and data:
            # The stream reached normal EOF. Interrupted or failed synthesis never gets cached.
            await asyncio.to_thread(self._write, path, (*fmt, bytes(data)))

    @staticmethod
    def _read(path: Path) -> _Pcm | None:
        try:
            if time.time() - path.stat().st_mtime >= _TTL_SECONDS:
                return None
            with wave.open(str(path), "rb") as audio:
                rate, channels = audio.getframerate(), audio.getnchannels()
                count = audio.getnframes()
                if (audio.getsampwidth() != 2 or channels not in (1, 2) or not 0 < rate <= 48000
                        or not 0 < count <= rate * _MAX_SECONDS or count * channels * 2 > _MAX_BYTES):
                    return None
                pcm = audio.readframes(count)
                return (rate, channels, pcm) if len(pcm) == count * channels * 2 else None
        except (OSError, EOFError, wave.Error):
            return None

    def _write(self, path: Path, pcm: _Pcm) -> None:
        temporary = None
        try:
            self._directory.mkdir(mode=0o700, parents=True, exist_ok=True)
            with tempfile.NamedTemporaryFile(dir=self._directory, delete=False) as file:
                temporary = Path(file.name)
                with wave.open(file, "wb") as audio:
                    rate, channels, data = pcm
                    audio.setparams((channels, 2, rate, 0, "NONE", "not compressed"))
                    audio.writeframes(data)
            temporary.replace(path)
            entries = sorted(self._directory.glob("*.wav"), key=lambda item: item.stat().st_mtime, reverse=True)
            for entry in entries[_MAX_ENTRIES:]:
                entry.unlink(missing_ok=True)
        except (OSError, wave.Error) as error:
            logger.debug("【结束语】音频缓存写入跳过 error=%s", type(error).__name__)
        finally:
            if temporary is not None:
                with suppress(OSError):
                    temporary.unlink(missing_ok=True)
