"""mock 后端端到端冒烟测试：真实 uvicorn + 真实 WebSocket 客户端，无需 GPU。

本脚本**逐字复刻 DashScope Java SDK 的线上时序**（握手 ``?model=`` + ``Authorization: Bearer``、
上行音频字段名 ``audio``、``session.update`` / ``response.create`` 报文结构），
因此它同时是对 ``BailianRealtimeOmniV3Adapter`` 零改动接入的一次可执行验证。

运行::

    python tests/mock_smoke.py            # 跑全部场景
    python tests/mock_smoke.py voice      # 只跑名字含 voice 的场景

覆盖场景：握手鉴权、session.update、完整语音轮次、用户打断(barge-in)、
空闲 response.cancel 良性错误、待应答窗口取消后会话仍可收敛、
系统播报(speakText)原文朗读与抢占、Function Calling 全链路 + ASR 转写时序。
"""

from __future__ import annotations

import asyncio
import inspect
import json
import math
import os
import socket
import sys
import threading
import time
from typing import Any, Callable, Dict, List, Optional, Tuple

import numpy as np

_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
if _ROOT not in sys.path:
    sys.path.insert(0, _ROOT)

import uvicorn                                                            # noqa: E402
import websockets                                                         # noqa: E402
from app import audio as audio_util                                       # noqa: E402
from app.config import AdapterConfig, load_config                         # noqa: E402
from app.server import create_app                                         # noqa: E402

MODEL = "qwen3-omni-flash-realtime"   # BailianRealtimeOmniV3Adapter.supports() 认的名字
API_KEY = "sk-intranet-test"
IN_RATE = 16000
OUT_RATE = 24000
SPEAK_PREFIX = "系统播报：请一字不差地朗读以下文字给用户，不要回答、添加、修改或省略任何内容："
SPEAK_TEXT = "感谢您的来电，祝您生活愉快，再见。"
JAVA_TOOLS = [
    {
        "type": "function",
        "name": "query_order",
        "description": "根据订单号查询订单状态",
        "parameters": {
            "type": "object",
            "properties": {"order_id": {"type": "string", "description": "订单号"}},
            "required": ["order_id"],
        },
    }
]


def expect(condition: Any, message: str) -> None:
    if not condition:
        raise AssertionError(message)


def index_of(kinds: List[str], event_type: str) -> int:
    try:
        return kinds.index(event_type)
    except ValueError:
        return -1


# ─────────────────────────── 报文构造（对齐 Java 侧） ───────────────────────────


def tone(ms: int, rate: int = IN_RATE, freq: float = 440.0, amplitude: float = 0.3) -> bytes:
    samples = int(rate * ms / 1000)
    t = np.arange(samples, dtype=np.float64) / rate
    return audio_util.float32_to_pcm((amplitude * np.sin(2.0 * math.pi * freq * t)).astype(np.float32))


def quiet(ms: int, rate: int = IN_RATE) -> bytes:
    return b"\x00" * audio_util.bytes_for_ms(ms, rate)


def b64(pcm: bytes) -> str:
    return audio_util.b64_encode(pcm)


def java_session_update(instructions: str = "你是电话客服坐席。", tools: Optional[List[Dict[str, Any]]] = None) -> Dict[str, Any]:
    """等价于 BailianRealtimeOmniV3Session.sessionUpdateJson()"""
    session: Dict[str, Any] = {
        "modalities": ["text", "audio"],
        "voice": "Chelsie",
        "instructions": instructions,
        "input_audio_format": "pcm",
        "output_audio_format": "pcm",
        "turn_detection": {
            "type": "server_vad",
            "threshold": 0.5,
            "silence_duration_ms": 700,
            "interrupt_response": True,
        },
        "input_audio_transcription": {"model": "qwen3-asr-flash-realtime"},
    }
    if tools:
        session["tools"] = tools
    return {"type": "session.update", "session": session}


def java_append(pcm: bytes) -> Dict[str, Any]:
    """等价于 conversation.appendAudio(base64)：字段名是 ``audio``，不是 OpenAI 的 ``delta``"""
    return {"type": "input_audio_buffer.append", "audio": b64(pcm)}


def java_response_create(instructions: str) -> Dict[str, Any]:
    """等价于 BailianRealtimeOmniV3Session.doSendTextAndRespond()（注意 modalities 顺序为 audio,text）"""
    return {
        "type": "response.create",
        "response": {"modalities": ["audio", "text"], "instructions": instructions},
    }


def java_function_output(call_id: str, output_json: str) -> Dict[str, Any]:
    """等价于 BailianRealtimeOmniV3Session.submitFunctionResult()"""
    return {
        "type": "conversation.item.create",
        "item": {"type": "function_call_output", "call_id": call_id, "output": output_json},
    }


async def feed_utterance(client: "Client", speech_ms: int = 600, silence_ms: int = 1000, frame_ms: int = 100) -> None:
    """按帧投喂一句话：先语音后静音，静音时长须超过 turn_detection.silence_duration_ms 才会断句"""
    for _ in range(speech_ms // frame_ms):
        await client.send(java_append(tone(frame_ms)))
    for _ in range(silence_ms // frame_ms):
        await client.send(java_append(quiet(frame_ms)))


# ─────────────────────────── 服务端与客户端 ───────────────────────────


def _free_port() -> int:
    with socket.socket() as sock:
        sock.bind(("127.0.0.1", 0))
        return int(sock.getsockname()[1])


class Server:
    """守护线程里跑一个真实 uvicorn 实例（与生产部署形态一致，而非 TestClient 的进程内模拟）"""

    def __init__(self, cfg: AdapterConfig) -> None:
        self.cfg = cfg
        self.port = _free_port()
        config = uvicorn.Config(
            create_app(cfg),
            host="127.0.0.1",
            port=self.port,
            log_level="warning",
            access_log=False,
            ws_max_size=max(cfg.server.max_message_bytes, 1 << 20),
        )
        self._server = uvicorn.Server(config)
        self._thread = threading.Thread(target=self._server.run, name="v3ws-test-server", daemon=True)

    def __enter__(self) -> "Server":
        self._thread.start()
        deadline = time.time() + 20
        while time.time() < deadline:
            if self._server.started:
                return self
            time.sleep(0.05)
        raise RuntimeError("测试服务启动超时")

    def __exit__(self, *_exc: Any) -> bool:
        self._server.should_exit = True
        self._thread.join(timeout=10)
        return False

    @property
    def url(self) -> str:
        return f"ws://127.0.0.1:{self.port}{self.cfg.server.path}"


def _headers_kwarg() -> str:
    """websockets 14+ 用 ``additional_headers``，12/13 用 ``extra_headers``

    参数校验发生在 await 阶段而非 ``connect()`` 调用阶段，因此无法用 try/except TypeError 区分，
    只能先探签名。
    """
    try:
        params = inspect.signature(websockets.connect).parameters
    except (TypeError, ValueError):  # pragma: no cover - 极少数封装形式取不到签名
        return "extra_headers"
    return "additional_headers" if "additional_headers" in params else "extra_headers"


_HEADERS_KWARG = _headers_kwarg()


class Client:
    """模拟 DashScope Java SDK 的 WebSocket 客户端"""

    def __init__(self, url: str, api_key: Optional[str] = API_KEY, model: Optional[str] = MODEL) -> None:
        # SDK 的握手地址就是 url + "?model=" + model，不带 Sec-WebSocket-Protocol
        self.url = f"{url}?model={model}" if model else url
        self.headers = {"Authorization": f"Bearer {api_key}"} if api_key else {}
        self.seen: List[Dict[str, Any]] = []
        self.ws: Any = None

    async def connect(self, timeout: float = 10.0) -> None:
        kwargs: Dict[str, Any] = {"max_size": None, _HEADERS_KWARG: self.headers}
        self.ws = await asyncio.wait_for(websockets.connect(self.url, **kwargs), timeout)

    async def send(self, payload: Dict[str, Any]) -> None:
        await self.ws.send(json.dumps(payload, ensure_ascii=False))

    async def recv(self, timeout: float = 15.0) -> Dict[str, Any]:
        event = json.loads(await asyncio.wait_for(self.ws.recv(), timeout))
        self.seen.append(event)
        return event

    async def collect(self, predicate: Callable[[Dict[str, Any]], bool], timeout: float = 30.0) -> List[Dict[str, Any]]:
        """持续收事件直到 predicate 命中，返回本轮收集到的全部事件（含命中项）"""
        deadline = time.monotonic() + timeout
        collected: List[Dict[str, Any]] = []
        while True:
            remaining = deadline - time.monotonic()
            if remaining <= 0:
                raise AssertionError(f"等待条件超时({timeout}s), 本轮已收到: {[e.get('type') for e in collected]}")
            event = await self.recv(remaining)
            collected.append(event)
            if predicate(event):
                return collected

    async def until(self, event_type: str, timeout: float = 30.0) -> List[Dict[str, Any]]:
        return await self.collect(lambda e: e.get("type") == event_type, timeout)

    async def drain(self, seconds: float = 1.0) -> List[Dict[str, Any]]:
        """静默期收尾：把还在路上的事件全部收干净，用于校验 created/done 配对"""
        collected: List[Dict[str, Any]] = []
        deadline = time.monotonic() + seconds
        while time.monotonic() < deadline:
            try:
                collected.append(await self.recv(max(0.05, deadline - time.monotonic())))
            except asyncio.TimeoutError:
                break
        return collected

    async def close(self) -> None:
        if self.ws is not None:
            await self.ws.close()


def make_config(**overrides: Any) -> AdapterConfig:
    """基于 config/adapter.yaml 派生测试配置；overrides 用 ``section__field`` 形式"""
    cfg = load_config()
    cfg.server.max_sessions = 4
    cfg.server.log_level = "WARNING"
    cfg.server.accept_any_path = False
    cfg.auth.api_keys = [API_KEY]
    cfg.backend.provider = "mock"
    cfg.backend.mock_first_audio_ms = 20
    cfg.backend.mock_realtime_factor = 0.05     # 5% 实时率：快速产出，测试不必等满整段音频
    cfg.vad.provider = "energy"                 # 零依赖，且对合成正弦音判定确定
    cfg.output.pacing_enabled = False           # 关闭节流，否则会按真实播放时钟拉长用例耗时
    cfg.asr.provider = "none"
    cfg.asr.pre_response_wait_ms = 200
    for key, value in overrides.items():
        section, _, field = key.partition("__")
        setattr(getattr(cfg, section), field, value)
    return cfg


async def open_client(url: str, configure: bool = True, tools: Optional[List[Dict[str, Any]]] = None) -> Client:
    client = Client(url)
    await client.connect()
    created = await client.recv()
    expect(created.get("type") == "session.created", f"首个事件应为 session.created, 实际 {created.get('type')}")
    expect(bool((created.get("session") or {}).get("id")), "session.created 缺 session.id，Java SDK 会 NPE")
    if configure:
        await client.send(java_session_update(tools=tools))
        await client.until("session.updated")
    return client


# ─────────────────────────── 场景 ───────────────────────────


async def scenario_handshake(url: str) -> None:
    client = await open_client(url, configure=False)
    session = (client.seen[0].get("session") or {})
    expect(session.get("input_audio_format") == "pcm", f"input_audio_format 应为 pcm: {session}")
    expect(session.get("output_audio_format") == "pcm", f"output_audio_format 应为 pcm: {session}")
    expect(session.get("output_sample_rate") == OUT_RATE or session.get("sample_rate") is None,
           f"下行采样率必须是 {OUT_RATE}Hz（Java 侧硬编码）: {session}")
    await client.close()

    # 错误口令必须在握手阶段被拒绝，而不是接入后再断
    rejected = ""
    try:
        bad = Client(url, api_key="sk-wrong-key")
        await bad.connect()
        await bad.recv(3.0)
    except AssertionError:
        raise
    except Exception as exc:  # noqa: BLE001 - 各版本 websockets 的拒绝异常类型不同
        rejected = f"{type(exc).__name__}"
    expect(bool(rejected), "错误口令未被拒绝，auth.api_keys 未生效")
    print(f"       错误口令被拒({rejected})")


async def scenario_session_update(url: str) -> None:
    client = Client(url)
    await client.connect()
    created_id = ((await client.recv()).get("session") or {}).get("id")
    await client.send(java_session_update(tools=JAVA_TOOLS))
    updated = (await client.until("session.updated"))[-1]
    session = updated.get("session") or {}
    expect(session.get("id") == created_id, f"session.updated 的 id 必须与 session.created 一致: {session.get('id')}")
    expect(session.get("voice") == "Chelsie", f"voice 未回显: {session.get('voice')}")
    turn = session.get("turn_detection") or {}
    expect(turn.get("type") == "server_vad", f"turn_detection.type 未回显: {turn}")
    expect(turn.get("silence_duration_ms") == 700, f"silence_duration_ms 未回显: {turn}")
    expect(turn.get("interrupt_response") is True, f"interrupt_response 未回显: {turn}")
    expect(len(session.get("tools") or []) == 1, f"tools 未回显: {session.get('tools')}")
    await client.close()


async def scenario_voice_turn(url: str) -> None:
    """一次完整语音轮次的事件顺序，与 Java dispatch() 的依赖逐条对齐"""
    client = await open_client(url)
    await feed_utterance(client)
    collected = await client.until("response.done", timeout=40)
    kinds = [str(e.get("type")) for e in collected]

    order = [
        "input_audio_buffer.speech_started",
        "input_audio_buffer.speech_stopped",
        "input_audio_buffer.committed",
        "conversation.item.created",
        "response.created",
        "response.audio.delta",
        "response.audio.done",
        "response.audio_transcript.done",
        "response.done",
    ]
    positions = {name: index_of(kinds, name) for name in order}
    missing = [name for name, pos in positions.items() if pos < 0]
    expect(not missing, f"缺失关键事件: {missing}; 实际序列: {kinds}")
    for former, latter in zip(order, order[1:]):
        expect(positions[former] < positions[latter],
               f"事件顺序错误: {former}({positions[former]}) 应早于 {latter}({positions[latter]})")

    # audio.done 必须早于 response.done：Java handleBotAudioDone 要先落 botAudio，handleResponseDone 才有数据可存
    created = collected[positions["response.created"]]
    done = collected[positions["response.done"]]
    response_id = (created.get("response") or {}).get("id")
    expect(bool(response_id), "response.created 缺 response.id，Java SDK 会 NPE")
    expect((done.get("response") or {}).get("id") == response_id, "response.done 的 response.id 与 created 不一致")
    # finish_reason=length 不得上报为非 completed，否则 Java 误判为被打断并跳过 afterTurn
    status = (done.get("response") or {}).get("status")
    expect(status == "completed", f"正常轮次终态应为 completed, 实际 {status}（Java 会误判为被打断）")

    deltas = [e for e in collected if e.get("type") == "response.audio.delta"]
    expect(len(deltas) > 1, f"下行音频应分片流式下发, 实际 {len(deltas)} 片")
    audio_bytes = 0
    item_ids = set()
    for delta in deltas:
        expect(delta.get("response_id") == response_id, f"audio.delta 的 response_id 不一致: {delta}")
        item_ids.add(delta.get("item_id"))
        pcm = audio_util.b64_decode(delta.get("delta") or "")
        expect(bool(pcm) and len(pcm) % 2 == 0, f"audio.delta 的 Base64 解出的 PCM 非法: {len(pcm)} 字节")
        expect(not pcm.startswith(b"RIFF"), "audio.delta 里混入了 WAV 头，Java 侧会播出爆音")
        audio_bytes += len(pcm)
    expect(len(item_ids) == 1, f"同一轮次出现多个 item_id: {item_ids}")
    expect(collected[positions["response.audio.done"]].get("item_id") in item_ids,
           "audio.done 的 item_id 与 audio.delta 不一致")
    transcript = collected[positions["response.audio_transcript.done"]].get("transcript")
    expect(bool(transcript), "audio_transcript.done 缺 transcript，通话记录会丢失机器人文本")
    expect(abs(audio_util.bytes_to_ms(audio_bytes, OUT_RATE) - 2000) < 400,
           f"下行音频时长应约为 mock 的 2000ms, 实际 {audio_util.bytes_to_ms(audio_bytes, OUT_RATE):.0f}ms")
    print(f"       下行音频 {audio_bytes} 字节(≈{audio_util.bytes_to_ms(audio_bytes, OUT_RATE):.0f}ms), "
          f"{len(deltas)} 片, 事件 {len(kinds)} 条")
    await client.close()


async def scenario_barge_in(url: str) -> None:
    """用户抢话：必须上报 speech_started，且被打断的响应以 cancelled 收尾"""
    client = await open_client(url)
    await feed_utterance(client)
    await client.until("response.audio.delta", timeout=30)      # 确认机器人已开始出声
    await feed_utterance(client, speech_ms=600, silence_ms=200)  # 用户抢话

    def interrupted(event: Dict[str, Any]) -> bool:
        return event.get("type") == "response.done" and (event.get("response") or {}).get("status") == "cancelled"

    collected = await client.collect(interrupted, timeout=30)
    kinds = [str(e.get("type")) for e in collected]
    expect(index_of(kinds, "input_audio_buffer.speech_started") >= 0,
           f"打断未上报 speech_started，Java 侧 Barge-in 全链路会失效: {kinds}")
    # 打断后必须立刻静音：cancelled 之后不得再有该响应的音频
    cancelled_id = (collected[-1].get("response") or {}).get("id")
    tail = await client.drain(0.6)
    leaked = [e for e in tail if e.get("type") == "response.audio.delta" and e.get("response_id") == cancelled_id]
    expect(not leaked, f"打断后仍有 {len(leaked)} 片音频外泄，用户会听到被截断的话继续播")
    await client.close()


async def scenario_cancel_idle(url: str) -> None:
    """无活跃响应时收到 response.cancel：必须回 Java isBenignCancelError 认得的良性错误"""
    client = await open_client(url)
    await client.send({"type": "response.cancel"})
    collected = await client.until("error", timeout=10)
    error = collected[-1].get("error") or {}
    expect(error.get("param") == "response.cancel", f"error.param 不符: {error}")
    expect(error.get("code") == "invalid_value", f"error.code 不符: {error}")
    # 良性错误之后会话必须仍然可用
    await client.send(java_response_create(SPEAK_PREFIX + SPEAK_TEXT))
    after = await client.until("response.done", timeout=30)
    expect((after[-1].get("response") or {}).get("status") == "completed",
           "良性取消错误之后会话未能继续应答")
    await client.close()


async def scenario_cancel_pending(url: str) -> None:
    """在 speech_stopped → response.created 的待应答窗口内取消：会话必须仍然收敛

    Java 侧 cancelResponse() 在 autoResponsePending 为真时也会发，若适配层不给出
    「response.done(cancelled)」或「良性 error」二者之一，autoResponsePending 会永久悬挂，
    此后所有系统播报都被压在 pendingInjectText 里，机器人彻底静默。
    """
    client = await open_client(url)
    await feed_utterance(client, speech_ms=600, silence_ms=760)
    await client.send({"type": "response.cancel"})               # 抢在 response.created 之前
    await client.drain(2.5)
    kinds = [str(e.get("type")) for e in client.seen]

    created = kinds.count("response.created")
    done = kinds.count("response.done")
    benign = any(e.get("type") == "error"
                 and (e.get("error") or {}).get("param") == "response.cancel"
                 and (e.get("error") or {}).get("code") == "invalid_value" for e in client.seen)
    expect(created == done or benign,
           f"response.created({created})/response.done({done}) 未配对且无良性错误回执，Java 状态机会悬挂: {kinds}")

    # 收敛后必须还能正常应答
    await client.send(java_response_create(SPEAK_PREFIX + SPEAK_TEXT))
    after = await client.until("response.done", timeout=30)
    expect((after[-1].get("response") or {}).get("status") == "completed", "待应答窗口取消后会话未能恢复")
    print(f"       created/done={created}/{done}, 良性错误={benign}")
    await client.close()


async def scenario_speak_text(url: str) -> None:
    """speakText 原文朗读：走 verbatim 模式，产出完整音频并以 completed 收尾"""
    client = await open_client(url, tools=JAVA_TOOLS)
    await client.send(java_response_create(SPEAK_PREFIX + SPEAK_TEXT))
    collected = await client.until("response.done", timeout=30)
    kinds = [str(e.get("type")) for e in collected]
    expect(kinds[0] == "response.created", f"播报的首个事件应为 response.created: {kinds}")
    expect(index_of(kinds, "response.audio.delta") >= 0, f"播报无音频下发: {kinds}")
    expect(index_of(kinds, "response.audio.done") < index_of(kinds, "response.done"),
           "audio.done 必须早于 response.done")
    expect((collected[-1].get("response") or {}).get("status") == "completed",
           f"播报终态应为 completed: {collected[-1]}")
    await client.close()


async def scenario_announce_preempt(url: str) -> None:
    """播报抢占：正在生成时收到 speakText，旧响应必须被中止，新播报必须正常完成"""
    client = await open_client(url)
    await feed_utterance(client)
    await client.until("response.audio.delta", timeout=30)
    await client.send(java_response_create(SPEAK_PREFIX + SPEAK_TEXT))

    dones: List[Dict[str, Any]] = []

    def two_dones(event: Dict[str, Any]) -> bool:
        if event.get("type") == "response.done":
            dones.append(event)
        return len(dones) >= 2

    await client.collect(two_dones, timeout=40)
    statuses = [(d.get("response") or {}).get("status") for d in dones]
    ids = [(d.get("response") or {}).get("id") for d in dones]
    expect(len(set(ids)) == 2, f"两次 response.done 应属于不同响应: {ids}")
    expect(statuses[0] in ("cancelled", "incomplete", "failed"),
           f"被抢占的响应终态应非 completed, 实际 {statuses[0]}")
    expect(statuses[-1] == "completed", f"抢占后的播报应正常完成, 实际 {statuses[-1]}")
    print(f"       终态序列={statuses}")
    await client.close()


async def scenario_function_calling(url: str) -> None:
    """ASR 转写时序 + Function Calling 请求与结果回传全链路"""
    client = await open_client(url, tools=JAVA_TOOLS)
    await feed_utterance(client)
    collected = await client.until("response.done", timeout=40)
    kinds = [str(e.get("type")) for e in collected]

    # 1) 用户转写必须先于 response.created 下发，Java 的关键字型技能拦截器才有抢跑取消的机会
    transcript_pos = index_of(kinds, "conversation.item.input_audio_transcription.completed")
    expect(transcript_pos >= 0, f"未上报用户转写，通话记录音文对账与关键字拦截会失效: {kinds}")
    expect(transcript_pos < index_of(kinds, "response.created"),
           "用户转写必须早于 response.created，否则拦截器来不及取消自动应答")
    user_text = collected[transcript_pos].get("transcript")
    expect(bool(user_text), "转写事件缺 transcript 字段")
    expect(bool(collected[transcript_pos].get("item_id")), "转写事件缺 item_id")

    # 2) 工具调用请求：call_id / name / arguments 三字段缺一不可
    call_pos = index_of(kinds, "response.function_call_arguments.done")
    expect(call_pos >= 0, f"未下发工具调用请求: {kinds}")
    call = collected[call_pos]
    expect(bool(call.get("call_id")), f"工具调用缺 call_id: {call}")
    expect(call.get("name") == "query_order", f"工具名不符: {call.get('name')}")
    expect(bool(call.get("arguments")), f"工具参数为空: {call}")
    response_id = (collected[index_of(kinds, "response.created")].get("response") or {}).get("id")
    expect(call.get("response_id") == response_id, "工具调用事件的 response_id 与本轮不一致")
    expect((collected[-1].get("response") or {}).get("status") == "completed",
           f"工具调用轮次终态应为 completed: {collected[-1]}")

    # 3) 回传结果并续答：完全照搬 Java submitFunctionResult(callId, output, true) 的两条报文
    await client.send(java_function_output(call["call_id"], json.dumps({"status": "shipped"}, ensure_ascii=False)))
    expect(index_of([str(e.get("type")) for e in await client.until("conversation.item.created")],
                    "conversation.item.created") >= 0, "function_call_output 未回执 item.created")
    await client.send({"type": "response.create"})               # Java 侧不带 response 对象
    follow = await client.until("response.done", timeout=40)
    follow_kinds = [str(e.get("type")) for e in follow]
    expect(index_of(follow_kinds, "response.created") >= 0, f"续答未产生新响应: {follow_kinds}")
    expect((follow[-1].get("response") or {}).get("status") == "completed",
           f"续答终态应为 completed: {follow[-1]}")
    expect((follow[-1].get("response") or {}).get("id") != response_id, "续答复用了上一个 response.id")
    expect(index_of(follow_kinds, "response.audio.delta") >= 0, f"续答无音频下发: {follow_kinds}")
    print(f"       转写={user_text!r}, 工具={call.get('name')}({call.get('call_id')})")
    await client.close()


async def scenario_concurrency(url: str) -> None:
    """多路并发：验证 VAD 检测器进程内共享后各会话状态互不串扰"""
    async def one(idx: int) -> Tuple[int, str]:
        client = await open_client(url)
        await feed_utterance(client)
        collected = await client.until("response.done", timeout=60)
        await client.close()
        return idx, str((collected[-1].get("response") or {}).get("status"))

    results = await asyncio.gather(*(one(i) for i in range(3)))
    bad = [r for r in results if r[1] != "completed"]
    expect(not bad, f"并发会话未全部正常收敛: {results}")
    print("       3 路并发全部 completed")


# ─────────────────────────── 运行器 ───────────────────────────

# 每个场景独立的配置，避免相互干扰
SCENARIOS: List[Tuple[str, Callable[[str], Any], Dict[str, Any]]] = [
    ("handshake", scenario_handshake, {}),
    ("session_update", scenario_session_update, {}),
    ("voice_turn", scenario_voice_turn, {}),
    ("barge_in", scenario_barge_in, {"backend__mock_realtime_factor": 0.5}),
    ("cancel_idle", scenario_cancel_idle, {}),
    ("cancel_pending", scenario_cancel_pending, {"backend__mock_realtime_factor": 0.5}),
    ("speak_text", scenario_speak_text, {}),
    ("announce_preempt", scenario_announce_preempt, {"backend__mock_realtime_factor": 0.5}),
    ("function_calling", scenario_function_calling,
     {"asr__provider": "omni", "backend__mock_tool_trigger": "mock 转写"}),
    ("concurrency", scenario_concurrency, {"server__max_sessions": 8}),
]


def main(argv: List[str]) -> int:
    keyword = argv[1] if len(argv) > 1 else ""
    selected = [s for s in SCENARIOS if keyword in s[0]]
    if not selected:
        print(f"没有匹配 {keyword!r} 的场景；可选: {', '.join(s[0] for s in SCENARIOS)}")
        return 2
    failed: List[str] = []
    for name, runner, overrides in selected:
        cfg = make_config(**overrides)
        started = time.monotonic()
        try:
            with Server(cfg) as server:
                asyncio.get_event_loop().run_until_complete(runner(server.url))
        except AssertionError as exc:
            failed.append(name)
            print(f"[FAIL] {name}: {exc}")
        except Exception as exc:  # noqa: BLE001
            failed.append(name)
            print(f"[ERR ] {name}: {type(exc).__name__}: {exc}")
        else:
            print(f"[ ok ] {name}  ({(time.monotonic() - started) * 1000:.0f}ms)")
    print("-" * 60)
    print(f"共 {len(selected)} 个场景, 通过 {len(selected) - len(failed)} 个, 失败 {len(failed)} 个")
    if failed:
        print("失败场景: " + ", ".join(failed))
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
