"""豆包语音合成大模型 2.0（双向流式 WebSocket）的 LiveKit TTS 插件。

协议（v3 二进制帧，见 protocol.py）：
    客户端 → StartConnection       建立逻辑连接（预热阶段完成）
    服务端 ← ConnectionStarted     连接可用
    客户端 → StartSession          建立合成会话（音色/采样率/语速等参数）
    服务端 ← SessionStarted        会话就绪，可以流式送文本
    客户端 → TaskRequest(text)     持续送入 LLM 增量文本
    服务端 ← TTSSentenceStart/TTSResponse(音频)/TTSSentenceEnd
    客户端 → FinishSession         文本送完，等尾部音频
    服务端 ← SessionFinished       合成完成
    服务端 ← SessionFailed/错误帧   任何阶段出错

实时性与可靠性设计：
  * PrewarmWsPool 预热连接，且预热时就完成 StartConnection→ConnectionStarted
    握手。每通最多一个提前建立的 StartSession，在 LLM 生成时并行握手；
  * 豆包文档未明说空闲多久断开（错误码里有 "client send timeout：客户端
    长时间未发送数据，触发空闲超时断开"），预热池按 DOUBAO_PREWARM_MAX_AGE
    主动轮换，永远不靠近服务端红线；
  * StartSession 若因拿到刚好被服务端断开的连接而失败，本地立刻换一条
    连接重试一次（此时还没消费任何文本，重试零成本），保证不会因坏连接
    丢掉一段回复；
  * 框架对每段回复新建一个 SynthesizeStream（新连接），说完即关，
    被打断时框架直接 cancel 本流，连接随之关闭，池子自动补新。
"""

from __future__ import annotations

import asyncio
import json
import uuid

from livekit.agents import (
    DEFAULT_API_CONNECT_OPTIONS,
    APIConnectionError,
    APIConnectOptions,
    APIStatusError,
    tts,
)
from pydantic import JsonValue
from websockets.asyncio.client import ClientConnection

from ....common.ws_prewarm import PrewarmWsPool
from ....logging_utils import logger
from ...prepared import PreparableTTS
from ...websocket_stream import WebSocketSynthesisStream
from ....session_contract import ApiKeyAuth, DoubaoAuth
from . import protocol
from .protocol import Event

class DoubaoTTS(PreparableTTS):
    """豆包语音合成大模型 2.0 双向流式合成。参数由工厂显式注入，不读 env。"""

    def __init__(
        self,
        *,
        auth: ApiKeyAuth | DoubaoAuth,
        ws_url: str,
        resource_id: str,
        speaker: str,
        sample_rate: int,
        speech_rate: JsonValue,
        loudness_rate: JsonValue,
        prewarm_size: int = 1,
        prewarm_max_age: float = 20.0,
    ) -> None:
        super().__init__(
            capabilities=tts.TTSCapabilities(streaming=True),
            sample_rate=sample_rate,
            num_channels=1,
        )
        self._auth = auth
        self._resource_id = resource_id
        self._speaker = speaker
        self._speech_rate = speech_rate
        self._loudness_rate = loudness_rate
        # 网关地址由工厂按会话快照注入（无 config 回退）
        self._ws_base = ws_url
        # 预热池：建连后立即做 StartConnection 握手校验，坏连接进不了池
        self._pool = PrewarmWsPool(
            name="TTS(豆包)",
            url_provider=self._ws_url,
            size=prewarm_size,
            max_age=prewarm_max_age,
            headers_provider=self._ws_headers,
            warmup=self._start_connection,
        )

    @property
    def model(self) -> str:
        return self._resource_id

    @property
    def provider(self) -> str:
        return "doubao"

    async def _ws_url(self) -> str:
        return self._ws_base

    async def _ws_headers(self) -> dict[str, str]:
        headers = {
            "X-Api-Resource-Id": self._resource_id,
            "X-Api-Connect-Id": str(uuid.uuid4()),
        }
        if isinstance(self._auth, ApiKeyAuth):
            headers["X-Api-Key"] = self._auth.api_key.get_secret_value()
        else:
            app_id = self._auth.app_id.get_secret_value()
            headers.update({
                "X-Api-App-Id": app_id,
                "X-Api-App-Key": app_id,
                "X-Api-Access-Key": self._auth.access_token.get_secret_value(),
            })
        return headers

    @staticmethod
    async def _start_connection(ws: ClientConnection) -> None:
        """StartConnection 握手（预热阶段执行）：确认连接协议级可用。"""
        await ws.send(protocol.start_connection_frame())
        frame = protocol.parse_server_frame(await ws.recv())
        if frame.event != Event.CONNECTION_STARTED:
            raise APIStatusError(
                f"豆包 TTS 建连失败（event={frame.event}，code={frame.error_code}）："
                f"{frame.payload_text()}",
                status_code=500,
            )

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
    ) -> DoubaoSynthesizeStream:
        return DoubaoSynthesizeStream(tts_=self, conn_options=conn_options)

    def prepare_stream(self, *, conn_options: APIConnectOptions) -> DoubaoSynthesizeStream:
        return DoubaoSynthesizeStream(tts_=self, conn_options=conn_options, open_early=True)

    async def aclose(self) -> None:
        await self._pool.aclose()


class DoubaoSynthesizeStream(WebSocketSynthesisStream):
    """一段回复的流式合成。"""

    def __init__(self, *, tts_: DoubaoTTS, conn_options: APIConnectOptions, open_early: bool = False) -> None:
        super().__init__(model=tts_, conn_options=conn_options, pool=tts_._pool, open_early=open_early)
        self._doubao = tts_

    def _new_session_id(self) -> str:
        return str(uuid.uuid4())

    async def _handshake(self, ws: ClientConnection, session_id: str) -> None:
        """发 StartSession 并等待 SessionStarted。"""
        req_params = {
            "speaker": self._doubao._speaker,
            "audio_params": {
                "format": "pcm",  # 裸 PCM，无需解码，首帧最快
                "sample_rate": self._doubao.sample_rate,
                "speech_rate": self._doubao._speech_rate,
                "loudness_rate": self._doubao._loudness_rate,
                "enable_subtitle": False,
            },
        }
        req_params["audio_params"] = {key: value for key, value in req_params["audio_params"].items() if value is not None}
        if self._doubao.model == "seed-icl-2.0":
            req_params["model"] = "seed-tts-2.0-standard"
        await ws.send(protocol.start_session_frame(session_id, req_params))
        while True:
            frame = protocol.parse_server_frame(
                await asyncio.wait_for(ws.recv(), timeout=10.0)
            )
            if frame.event == Event.SESSION_STARTED:
                return
            if frame.msg_type == protocol.MSG_ERROR or frame.event in (
                Event.SESSION_FAILED,
                Event.CONNECTION_FAILED,
            ):
                raise APIStatusError(
                    f"豆包 TTS 会话启动失败（event={frame.event}，"
                    f"code={frame.error_code}）：{frame.payload_text()}",
                    status_code=frame.error_code or 500,
                )

    async def _send_text(self, ws: ClientConnection, session_id: str, first_token: str) -> None:
        """把 LLM 增量文本持续送给豆包；输入结束后发 FinishSession。"""
        await ws.send(protocol.task_request_frame(session_id, first_token))
        async for item in self._text_chunks():
            await ws.send(protocol.task_request_frame(session_id, item))
        # 文本送完：FinishSession 让服务端合成完尾部音频后回 SessionFinished
        await ws.send(protocol.finish_session_frame(session_id))

    async def _recv_audio(self, ws: ClientConnection, output_emitter: tts.AudioEmitter) -> None:
        """接收音频帧推给播放管线，直到 SessionFinished。"""
        async for raw in ws:
            if not isinstance(raw, bytes):
                continue  # v3 协议全部是二进制帧
            frame = protocol.parse_server_frame(raw)
            if frame.is_audio:
                if frame.payload:
                    output_emitter.push(frame.payload)
                continue
            if frame.event == Event.SESSION_FINISHED:
                return
            if frame.msg_type == protocol.MSG_ERROR or frame.event in (
                Event.SESSION_FAILED,
                Event.SESSION_CANCELED,
            ):
                raise APIStatusError(
                    f"豆包 TTS 任务失败（event={frame.event}，"
                    f"code={frame.error_code}）：{frame.payload_text()}",
                    status_code=frame.error_code or 500,
                )
            # TTSSentenceStart/TTSSentenceEnd 等状态帧仅在调试时关注
            if frame.event == Event.TTS_SENTENCE_START:
                try:
                    text = json.loads(frame.payload_text()).get("text", "")
                    logger.debug("【TTS】开始合成句子：%s", text)
                except Exception:
                    pass
        # 服务端没回 SessionFinished 就正常关闭了连接：按异常处理，触发重试
        raise APIConnectionError("豆包 TTS 连接在会话完成前被关闭")
