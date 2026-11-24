"""阿里云 NLS 流式文本语音合成（FlowingSpeechSynthesizer）的 LiveKit TTS 插件。

协议（WebSocket，JSON 指令 + 二进制 PCM 音频）：
    客户端 → StartSynthesis        建立合成会话（声音/采样率/音量等参数）
    服务端 ← SynthesisStarted      会话就绪，可以流式送文本
    客户端 → RunSynthesis(text)    持续送入 LLM 增量文本
    服务端 ← SentenceBegin/SentenceSynthesis/SentenceEnd + <二进制音频帧>
    客户端 → StopSynthesis         文本送完，等尾部音频
    服务端 ← SynthesisCompleted    合成完成
    服务端 ← TaskFailed            任何阶段出错

实时性设计：
  * 通过 PrewarmWsPool 预热连接，开启预合成时可与 LLM 生成并行握手；
  * 框架对每段回复新建一个 SynthesizeStream（新连接），说完即关，
    不存在复用旧连接踩 10 秒红线的问题；
  * 被打断时框架直接 cancel 本流，连接随之关闭，池子自动补新。
"""

from __future__ import annotations

import asyncio
import json
import time
import uuid

from livekit.agents import (
    DEFAULT_API_CONNECT_OPTIONS,
    APIConnectOptions,
    APIStatusError,
    tts,
)
from pydantic import JsonValue
from websockets.asyncio.client import ClientConnection

from ....common.aliyun_token import NlsTokenProvider
from ....common.ws_prewarm import PrewarmWsPool
from ....logging_utils import logger
from ...prepared import PreparableTTS
from ...websocket_stream import WebSocketSynthesisStream


def _msg_id() -> str:
    """NLS 要求 32 位 hex 的 message_id / task_id。"""
    return uuid.uuid4().hex


class AliyunTTS(PreparableTTS):
    """阿里云 NLS 流式文本语音合成。所有参数由工厂显式注入，不读 env／全局默认。"""

    def __init__(
        self,
        *,
        appkey: str,
        ws_url: str,
        token_manager: NlsTokenProvider,
        voice: str,
        sample_rate: int,
        volume: JsonValue,
        speech_rate: JsonValue,
        pitch_rate: JsonValue,
        prewarm_size: int = 1,
        prewarm_max_age: float = 8.0,
    ) -> None:
        super().__init__(
            capabilities=tts.TTSCapabilities(streaming=True),
            sample_rate=sample_rate,
            num_channels=1,
        )
        self._appkey = appkey
        self._voice = voice
        self._volume = volume
        self._speech_rate = speech_rate
        self._pitch_rate = pitch_rate
        # 网关地址与 Token 管理器均由工厂按会话快照注入（无 config 回退）
        self._ws_base = ws_url
        self._token_manager = token_manager
        # 预热池：每段回复消耗一条连接，池子随用随补
        self._pool = PrewarmWsPool(
            name="TTS",
            url_provider=self._ws_url,
            size=prewarm_size,
            max_age=prewarm_max_age,
        )

    @property
    def model(self) -> str:
        return "flowing-speech-synthesizer"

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

    def synthesize(
        self, text: str, *, conn_options: APIConnectOptions = DEFAULT_API_CONNECT_OPTIONS
    ) -> tts.ChunkedStream:
        # 非流式合成走流式实现包一层（用于 say() 等一次性文本）
        return self._synthesize_with_stream(text, conn_options=conn_options)

    def stream(
        self, *, conn_options: APIConnectOptions = DEFAULT_API_CONNECT_OPTIONS
    ) -> AliyunSynthesizeStream:
        return AliyunSynthesizeStream(tts_=self, conn_options=conn_options)

    def prepare_stream(self, *, conn_options: APIConnectOptions) -> AliyunSynthesizeStream:
        return AliyunSynthesizeStream(tts_=self, conn_options=conn_options, open_early=True)

    async def aclose(self) -> None:
        await self._pool.aclose()


class AliyunSynthesizeStream(WebSocketSynthesisStream):
    """一段回复的流式合成。"""

    def __init__(self, *, tts_: AliyunTTS, conn_options: APIConnectOptions, open_early: bool = False) -> None:
        super().__init__(model=tts_, conn_options=conn_options, pool=tts_._pool, open_early=open_early)
        self._nls = tts_

    def _new_session_id(self) -> str:
        return _msg_id()

    async def _handshake(self, ws: ClientConnection, task_id: str) -> None:
        """发 StartSynthesis 并等待 SynthesisStarted。"""
        start_cmd = {
            "header": {
                "message_id": _msg_id(),
                "task_id": task_id,
                "namespace": "FlowingSpeechSynthesizer",
                "name": "StartSynthesis",
                "appkey": self._nls._appkey,
            },
            "payload": {
                "voice": self._nls._voice,
                "format": "pcm",  # 裸 PCM，无需解码，首帧最快
                "sample_rate": self._nls.sample_rate,
                "volume": self._nls._volume,
                "speech_rate": self._nls._speech_rate,
                "pitch_rate": self._nls._pitch_rate,
                "enable_subtitle": False,
            },
        }
        start_cmd["payload"] = {key: value for key, value in start_cmd["payload"].items() if value is not None}
        await ws.send(json.dumps(start_cmd, ensure_ascii=False))
        while True:
            raw = await asyncio.wait_for(ws.recv(), timeout=10.0)
            if isinstance(raw, bytes):
                continue
            header = json.loads(raw).get("header", {})
            name = header.get("name")
            if name == "SynthesisStarted":
                return
            if name == "TaskFailed":
                raise APIStatusError(
                    f"TTS 启动失败：{header.get('status_text')}",
                    status_code=int(header.get("status", 500)),
                )

    async def _send_text(self, ws: ClientConnection, task_id: str, first_token: str) -> None:
        """把 LLM 增量文本持续送给 NLS；输入结束后发 StopSynthesis。"""

        async def _run_synthesis(text: str) -> None:
            cmd = {
                "header": {
                    "message_id": _msg_id(),
                    "task_id": task_id,
                    "namespace": "FlowingSpeechSynthesizer",
                    "name": "RunSynthesis",
                    "appkey": self._nls._appkey,
                },
                "payload": {"text": text},
            }
            await ws.send(json.dumps(cmd, ensure_ascii=False))

        await _run_synthesis(first_token)
        async for item in self._text_chunks():
            await _run_synthesis(item)
        # 文本送完：StopSynthesis 让服务端合成完尾部音频后回 SynthesisCompleted
        stop_cmd = {
            "header": {
                "message_id": _msg_id(),
                "task_id": task_id,
                "namespace": "FlowingSpeechSynthesizer",
                "name": "StopSynthesis",
                "appkey": self._nls._appkey,
            }
        }
        await ws.send(json.dumps(stop_cmd))

    async def _recv_audio(self, ws: ClientConnection, output_emitter: tts.AudioEmitter) -> None:
        """接收二进制音频帧推给播放管线，直到 SynthesisCompleted。"""
        async for raw in ws:
            if isinstance(raw, bytes):
                output_emitter.push(raw)
                continue
            header = json.loads(raw).get("header", {})
            name = header.get("name")
            if name == "SynthesisCompleted":
                return
            if name == "TaskFailed":
                raise APIStatusError(
                    f"TTS 任务失败：{header.get('status_text')}",
                    status_code=int(header.get("status", 500)),
                )
