"""阿里云 NLS 实时语音识别（SpeechTranscriber）的 LiveKit STT 插件。

协议（WebSocket，JSON 指令 + 二进制 PCM 音频）：
    客户端 → StartTranscription        开始任务
    服务端 ← TranscriptionStarted      任务就绪，可以推音频
    客户端 → <二进制 PCM 帧>            持续推流
    服务端 ← SentenceBegin             检测到一句话开始
    服务端 ← TranscriptionResultChanged 中间识别结果（一句话内持续更新）
    服务端 ← SentenceEnd               一句话识别结束（最终结果）
    客户端 → StopTranscription         结束任务
    服务端 ← TranscriptionCompleted    任务完成
    服务端 ← TaskFailed                任何阶段出错

实时性设计：
  * 通过 PrewarmWsPool 预热连接，电话接通时 StartTranscription 立刻可发，
    省掉 TLS + WebSocket 握手的几百毫秒；
  * 连接在整通电话期间持续复用（音频不断流，不会踩 10 秒无指令红线）；
  * max_sentence_silence 直接决定断句等待，由工厂映射电话默认值或模型槽的显式配置。
"""

from __future__ import annotations

import asyncio
import json
import time
import uuid

from livekit.agents import (
    DEFAULT_API_CONNECT_OPTIONS,
    APIConnectionError,
    APIConnectOptions,
    APIStatusError,
    stt,
)
from livekit.agents.utils import AudioBuffer
from websockets.asyncio.client import ClientConnection
from websockets.exceptions import ConnectionClosed

from ....common.aliyun_token import NlsTokenProvider
from ....common.ws_prewarm import PrewarmWsPool
from ....logging_utils import logger
from ....session_contract import JsonValue


def _msg_id() -> str:
    """NLS 要求 32 位 hex 的 message_id / task_id。"""
    return uuid.uuid4().hex


class AliyunSTT(stt.STT):
    """阿里云 NLS 实时语音识别。所有参数由工厂显式注入，不读 env／全局默认。"""

    def __init__(
        self,
        *,
        appkey: str,
        ws_url: str,
        token_manager: NlsTokenProvider,
        sample_rate: int,
        parameters: dict[str, JsonValue],
        language: str,
        prewarm_size: int = 1,
        prewarm_max_age: float = 8.0,
    ) -> None:
        super().__init__(
            capabilities=stt.STTCapabilities(
                streaming=True,
                interim_results=True,
                offline_recognize=False,
            )
        )
        self._appkey = appkey
        self._sample_rate = sample_rate
        self._parameters = parameters
        self._language = language
        # 网关地址与 Token 管理器均由工厂按会话快照注入（无 config 回退）
        self._ws_base = ws_url
        self._token_manager = token_manager
        # 预热池：保持一条随时可用的新鲜连接，电话接通即取即用
        self._pool = PrewarmWsPool(
            name="ASR",
            url_provider=self._ws_url,
            size=prewarm_size,
            max_age=prewarm_max_age,
        )

    @property
    def model(self) -> str:
        return "speech-transcriber"

    @property
    def provider(self) -> str:
        return "aliyun"

    async def _ws_url(self) -> str:
        """带 token 的网关地址（token 由注入的管理器缓存续期）。"""
        token = await self._token_manager.get_token()
        return f"{self._ws_base}?token={token}"

    def prewarm(self) -> None:
        """LiveKit 同步钩子：幂等启动池；就绪验证由工厂 await wait_ready。"""
        self._pool.start()

    async def wait_ready(self) -> None:
        """进房前等待首条连接完成鉴权／协议握手，失败向工厂传播。"""
        self.prewarm()
        await self._pool.wait_ready()

    async def _recognize_impl(
        self, buffer: AudioBuffer, *, language: object = None, conn_options: APIConnectOptions,
    ) -> stt.SpeechEvent:
        raise NotImplementedError("阿里 NLS 插件仅支持流式识别（stream）")

    def stream(
        self,
        *,
        language: object = None,
        conn_options: APIConnectOptions = DEFAULT_API_CONNECT_OPTIONS,
    ) -> AliyunRecognizeStream:
        return AliyunRecognizeStream(stt_=self, conn_options=conn_options)

    async def aclose(self) -> None:
        await self._pool.aclose()


class AliyunRecognizeStream(stt.RecognizeStream):
    """一路实时识别流（一通电话开一条，全程复用同一个 WebSocket）。"""

    def __init__(self, *, stt_: AliyunSTT, conn_options: APIConnectOptions) -> None:
        # 传 sample_rate 让基类自动把房间音频重采样到 ASR 需要的采样率
        super().__init__(stt=stt_, conn_options=conn_options, sample_rate=stt_._sample_rate)
        self._nls = stt_
        self._samples_sent = 0

    async def _run(self) -> None:
        t0 = time.perf_counter()
        ws, reused = await self._nls._pool.acquire()
        acquire_ms = (time.perf_counter() - t0) * 1000
        self._report_connection_acquired(acquire_ms / 1000, reused)
        logger.info("【ASR】取得连接（预热命中=%s，耗时 %.0fms）", "是" if reused else "否", acquire_ms)

        task_id = _msg_id()
        offset_ms = self._samples_sent * 1000 / self._nls._sample_rate
        try:
            await self._start_transcription(ws, task_id)
            send_task = asyncio.create_task(self._send_audio(ws, task_id))
            try:
                await self._recv_events(ws, task_id, offset_ms)
            finally:
                send_task.cancel()
                try:
                    await send_task
                except asyncio.CancelledError:
                    pass
        except ConnectionClosed as e:
            raise APIConnectionError(f"ASR WebSocket 连接断开：{e}") from e
        finally:
            try:
                await ws.close()
            except Exception:
                pass

    async def _start_transcription(self, ws: ClientConnection, task_id: str) -> None:
        """发 StartTranscription 并等待 TranscriptionStarted。"""
        start_cmd = {
            "header": {
                "message_id": _msg_id(),
                "task_id": task_id,
                "namespace": "SpeechTranscriber",
                "name": "StartTranscription",
                "appkey": self._nls._appkey,
            },
            "payload": {
                "format": "pcm",
                "sample_rate": self._nls._sample_rate,
                # 中间结果用于实时字幕与打断词数判定
                "enable_intermediate_result": True,
                "speech_noise_threshold": 0.4,
                **self._nls._parameters,
            },
        }
        await ws.send(json.dumps(start_cmd, ensure_ascii=False))
        # 等 TranscriptionStarted（期间收到 TaskFailed 直接报错）
        while True:
            raw = await asyncio.wait_for(ws.recv(), timeout=10.0)
            if isinstance(raw, bytes):
                continue
            header = json.loads(raw).get("header", {})
            name = header.get("name")
            if name == "TranscriptionStarted":
                return
            if name == "TaskFailed":
                raise APIStatusError(
                    f"ASR 启动失败：{header.get('status_text')}",
                    status_code=int(header.get("status", 500)),
                )

    async def _send_audio(self, ws: ClientConnection, task_id: str) -> None:
        """把房间音频持续推给 NLS；输入结束后发 StopTranscription。"""
        async for frame in self._input_ch:
            if isinstance(frame, self._FlushSentinel):
                continue  # NLS 无逐段 flush 概念，靠服务端静音断句
            await ws.send(frame.data.tobytes())
            self._samples_sent += frame.samples_per_channel
        # 音频输入结束（挂断）：通知服务端收尾
        stop_cmd = {
            "header": {
                "message_id": _msg_id(),
                "task_id": task_id,
                "namespace": "SpeechTranscriber",
                "name": "StopTranscription",
                "appkey": self._nls._appkey,
            }
        }
        await ws.send(json.dumps(stop_cmd))

    async def _recv_events(self, ws: ClientConnection, task_id: str, offset_ms: float) -> None:
        """接收识别事件并转成 LiveKit SpeechEvent。"""
        language = self._nls._language
        sentence_start = None
        async for raw in ws:
            if isinstance(raw, bytes):
                continue
            msg = json.loads(raw)
            header = msg.get("header", {})
            payload = msg.get("payload", {}) or {}
            name = header.get("name")

            if name == "SentenceBegin":
                sentence_start = payload.get("time")
                self._event_ch.send_nowait(
                    stt.SpeechEvent(type=stt.SpeechEventType.START_OF_SPEECH, request_id=task_id,
                                    alternatives=[stt.SpeechData(language=language, text="",
                                        metadata={"audio_start_ms": sentence_start, "task_id": task_id,
                                                  "sentence_id": payload.get("index"), "stream_offset_ms": offset_ms})])
                )
            elif name == "TranscriptionResultChanged":
                text = payload.get("result", "")
                if text:
                    self._event_ch.send_nowait(
                        stt.SpeechEvent(
                            type=stt.SpeechEventType.INTERIM_TRANSCRIPT,
                            request_id=task_id,
                            alternatives=[stt.SpeechData(
                                language=language, text=text,
                                metadata={"audio_start_ms": payload.get("begin_time", sentence_start),
                                          "audio_end_ms": payload.get("time"), "task_id": task_id,
                                          "sentence_id": payload.get("index"), "stream_offset_ms": offset_ms},
                            )],
                        )
                    )
            elif name == "SentenceEnd":
                text = payload.get("result", "")
                if text:
                    self._event_ch.send_nowait(
                        stt.SpeechEvent(
                            type=stt.SpeechEventType.FINAL_TRANSCRIPT,
                            request_id=task_id,
                            alternatives=[
                                stt.SpeechData(
                                    language=language,
                                    text=text,
                                    confidence=float(payload.get("confidence", 0.0)),
                                    metadata={"audio_start_ms": payload.get("begin_time", sentence_start),
                                              "audio_end_ms": payload.get("time"), "task_id": task_id,
                                              "sentence_id": payload.get("index"), "stream_offset_ms": offset_ms},
                                )
                            ],
                        )
                    )
                self._event_ch.send_nowait(
                    stt.SpeechEvent(type=stt.SpeechEventType.END_OF_SPEECH)
                )
            elif name == "TranscriptionCompleted":
                return
            elif name == "TaskFailed":
                raise APIStatusError(
                    f"ASR 任务失败：{header.get('status_text')}",
                    status_code=int(header.get("status", 500)),
                )
