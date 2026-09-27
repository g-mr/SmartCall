"""纯函数级校验：不启动服务、不需要 GPU，验证音频/协议/VAD/历史/后端解析的关键不变式。

运行::

    python tests/unit_checks.py

其中 ``check_openai_two_choices`` 直接固化了 vLLM-Omni 的返回形态（文本在 ``choices[0]``、
音频在 ``choices[1]`` 且为完整 WAV），这是最容易在版本升级时被改坏、又最难靠肉眼发现的一处。
"""

from __future__ import annotations

import asyncio
import math
import os
import sys
from typing import Any, Callable, Dict, List, Tuple

import numpy as np

_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
if _ROOT not in sys.path:
    sys.path.insert(0, _ROOT)

from app import audio as audio_util                                     # noqa: E402
from app.backend.base import KIND_AUDIO, KIND_FINISH, KIND_TEXT, KIND_USAGE, TurnRequest  # noqa: E402
from app.backend.openai_http import OpenAiHttpBackend, _StreamState, _ThinkStripper  # noqa: E402
from app.config import HistoryConfig, ModelConfig, load_config           # noqa: E402
from app.protocol import events                                          # noqa: E402
from app.protocol.session_model import (                                 # noqa: E402
    SessionState,
    TurnDetection,
    realtime_tools_to_chat,
)
from app.session.history import ConversationHistory, ToolCallRecord      # noqa: E402
from app.session.omni_session import OmniSession                         # noqa: E402
from app.vad.detector import TurnDetector, WebRtcDetector, create_detector  # noqa: E402

IN_RATE = 16000
OUT_RATE = 24000
# BailianRealtimeOmniV3Session.speakText() 的固定前缀，适配层据此进入「原文朗读」模式
SPEAK_PREFIX = "系统播报：请一字不差地朗读以下文字给用户，不要回答、添加、修改或省略任何内容："
# BailianRealtimeOmniV3Session.sessionUpdateJson() 的等价报文
JAVA_SESSION_UPDATE: Dict[str, Any] = {
    "type": "session.update",
    "session": {
        "modalities": ["text", "audio"],
        "voice": "Chelsie",
        "instructions": "你是电话客服坐席。",
        "input_audio_format": "pcm",
        "output_audio_format": "pcm",
        "turn_detection": {
            "type": "server_vad",
            "threshold": 0.5,
            "silence_duration_ms": 700,
            "interrupt_response": True,
        },
        "input_audio_transcription": {"model": "qwen3-asr-flash-realtime"},
        "tools": [
            {
                "type": "function",
                "name": "query_order",
                "description": "查询订单",
                "parameters": {
                    "type": "object",
                    "properties": {"order_id": {"type": "string"}},
                    "required": ["order_id"],
                },
            }
        ],
    },
}


# ─────────────────────────── 测试脚手架 ───────────────────────────

_CHECKS: List[Tuple[str, Callable[[], None]]] = []


def check(fn: Callable[[], None]) -> Callable[[], None]:
    _CHECKS.append((fn.__name__, fn))
    return fn


def expect(condition: Any, message: str) -> None:
    if not condition:
        raise AssertionError(message)


def tone(duration_ms: int, rate: int, freq: float = 440.0, amplitude: float = 0.3) -> bytes:
    samples = int(rate * duration_ms / 1000)
    t = np.arange(samples, dtype=np.float64) / rate
    return audio_util.float32_to_pcm((amplitude * np.sin(2.0 * math.pi * freq * t)).astype(np.float32))


def silence(duration_ms: int, rate: int = IN_RATE) -> bytes:
    return b"\x00" * audio_util.bytes_for_ms(duration_ms, rate)


# ─────────────────────────── 音频 ───────────────────────────


@check
def check_wav_roundtrip() -> None:
    """WAV 封装/解包必须无损：vLLM-Omni 回的是 WAV，下发给 Java 的必须是裸 PCM"""
    pcm = tone(300, OUT_RATE)
    wrapped = audio_util.wav_wrap(pcm, OUT_RATE)
    expect(wrapped[:4] == b"RIFF", "wav_wrap 未产出 RIFF 头")
    unwrapped, rate = audio_util.wav_unwrap(wrapped)
    expect(unwrapped == pcm, f"WAV 往返不一致: {len(unwrapped)} vs {len(pcm)} 字节")
    expect(rate == OUT_RATE, f"WAV 采样率解析错误: {rate}")


@check
def check_wav_unwrap_passthrough() -> None:
    """非 WAV 载荷必须原样返回：流式分片中只有首片带 RIFF 头"""
    raw = tone(100, OUT_RATE)
    unwrapped, rate = audio_util.wav_unwrap(raw)
    expect(unwrapped == raw, "裸 PCM 被误当成 WAV 处理")
    expect(rate is None, "裸 PCM 不应推断出采样率")


@check
def check_wav_unwrap_stereo_and_float() -> None:
    """立体声需降混为单声道、float32 需归一到 16bit（协议约定下行为 mono s16le）"""
    mono = tone(200, OUT_RATE)
    stereo = np.frombuffer(mono, dtype="<i2").repeat(2).astype("<i2").tobytes()
    header = b"RIFF" + (36 + len(stereo)).to_bytes(4, "little") + b"WAVE"
    header += b"fmt " + (16).to_bytes(4, "little")
    header += (1).to_bytes(2, "little") + (2).to_bytes(2, "little")          # PCM, 2 声道
    header += OUT_RATE.to_bytes(4, "little") + (OUT_RATE * 4).to_bytes(4, "little")
    header += (4).to_bytes(2, "little") + (16).to_bytes(2, "little")          # 块对齐, 位宽
    header += b"data" + len(stereo).to_bytes(4, "little") + stereo
    unwrapped, rate = audio_util.wav_unwrap(header)
    expect(rate == OUT_RATE, f"立体声 WAV 采样率解析错误: {rate}")
    expect(len(unwrapped) == len(mono), f"降混后长度应为单声道长度, 实际 {len(unwrapped)} vs {len(mono)}")
    expect(np.array_equal(np.frombuffer(unwrapped, dtype="<i2"), np.frombuffer(mono, dtype="<i2")),
           "左右声道相同的立体声降混后应与原单声道一致")


@check
def check_wav_unwrap_truncated_stream() -> None:
    """流式写入时 data 块长常为 0：必须按实际字节数取，不能因声明长度为 0 而丢音频"""
    pcm = tone(200, OUT_RATE)
    header = b"RIFF" + b"\xff\xff\xff\xff" + b"WAVE"
    header += b"fmt " + (16).to_bytes(4, "little")
    header += (1).to_bytes(2, "little") + (1).to_bytes(2, "little")
    header += OUT_RATE.to_bytes(4, "little") + (OUT_RATE * 2).to_bytes(4, "little")
    header += (2).to_bytes(2, "little") + (16).to_bytes(2, "little")
    header += b"data" + (0).to_bytes(4, "little") + pcm
    unwrapped, rate = audio_util.wav_unwrap(header)
    expect(unwrapped == pcm, "data 块长声明为 0 时音频被丢弃")
    expect(rate == OUT_RATE, f"采样率解析错误: {rate}")


@check
def check_resample_and_timing() -> None:
    pcm = tone(1000, OUT_RATE)
    down = audio_util.resample(pcm, OUT_RATE, IN_RATE)
    expect(abs(len(down) - len(pcm) * IN_RATE // OUT_RATE) <= 4, f"重采样长度偏差过大: {len(down)}")
    expect(audio_util.resample(pcm, OUT_RATE, OUT_RATE) is pcm, "同采样率重采样应直接返回原对象")
    expect(abs(audio_util.bytes_to_ms(audio_util.bytes_for_ms(700, IN_RATE), IN_RATE) - 700.0) < 1.0,
           "bytes_for_ms/bytes_to_ms 不互逆")
    pieces = list(audio_util.iter_chunks(pcm, audio_util.bytes_for_ms(100, OUT_RATE)))
    expect(all(len(p) % 2 == 0 for p in pieces), "音频分片出现奇数字节，会撕裂 16bit 采样点")
    expect(b"".join(pieces) == pcm, "分片拼接后与原 PCM 不一致")


# ─────────────────────────── 协议与会话状态 ───────────────────────────


@check
def check_session_state_merge() -> None:
    """Java 侧 session.update 报文必须被完整吸收，且 session.id 必须存在（SDK 从 session.created 读取）"""
    cfg = load_config()
    state = SessionState.create("qwen3-omni-flash-realtime", cfg.model, cfg.vad)
    expect(bool(state.id), "session.id 为空，Java SDK 会 NPE 中断读线程")
    # 客户端名只用于回显，上游一律用 default_model：resolved_model 恒等于 default_model
    expect(state.model == "qwen3-omni-flash-realtime", f"客户端原始模型名未保留(回显用): {state.model}")
    expect(state.resolved_model == cfg.model.default_model,
           f"上游模型名未统一为 default_model: {state.resolved_model}")
    state.merge(JAVA_SESSION_UPDATE["session"], cfg.model)
    expect(state.voice == "Chelsie", f"voice 未生效: {state.voice}")
    expect(state.input_audio_format == "pcm" and state.output_audio_format == "pcm", "音频格式字段未生效")
    expect(state.turn_detection.silence_duration_ms == 700, "turn_detection 未覆盖 VAD 参数")
    expect(state.turn_detection.interrupt_response is True, "interrupt_response 未生效，打断链路会失效")
    expect(len(state.tools) == 1, f"tools 未生效: {state.tools}")
    payload = state.to_dict()
    expect(payload.get("id") == state.id, "session.created/updated 的 session.id 与内部状态不一致")


@check
def check_session_state_nested_rate_negotiation() -> None:
    """电话直连话路(BailianRealtimeSession Omni 系列)用嵌套 audio.{input,output}.format.sample_rate
    声明 8kHz 上/下行；适配层必须据此把 input 与 output 都协商为 8000。漏掉上行会让 8kHz 被当 16kHz
    → 用户语音变速变调，模型听不懂(答非所问/反复重播开场白)、ASR 转写为空或乱码、VAD 时间轴压缩一半。
    V3 扁平报文不带嵌套结构，应保留配置默认(其上行确为 16kHz)；非白名单值不得带偏。"""
    cfg = load_config()
    # ① 电话话路：嵌套声明 input/output 均 8000 → 双向协商覆盖
    state = SessionState.create("qwen3-omni-plus-realtime", cfg.model, cfg.vad)
    expect(state.input_sample_rate == cfg.model.input_sample_rate, "初始上行采样率应取配置默认")
    state.merge({
        "modalities": ["text", "audio"],
        "audio": {
            "input": {"format": {"type": "pcm", "sample_rate": 8000}},
            "output": {"format": {"type": "pcm", "sample_rate": 8000}},
        },
    }, cfg.model)
    expect(state.input_sample_rate == 8000,
           f"嵌套上行采样率未协商为 8000(8kHz 上行会被当 16kHz→用户语音变调): {state.input_sample_rate}")
    expect(state.output_sample_rate == 8000, f"嵌套下行采样率未协商为 8000: {state.output_sample_rate}")
    # ② V3 扁平报文：无嵌套 audio.*.format → 保留配置默认
    v3 = SessionState.create("qwen3-omni-plus-realtime", cfg.model, cfg.vad)
    v3.merge(JAVA_SESSION_UPDATE["session"], cfg.model)
    expect(v3.input_sample_rate == cfg.model.input_sample_rate,
           f"V3 扁平报文不应改写上行采样率: {v3.input_sample_rate}")
    expect(v3.output_sample_rate == cfg.model.output_sample_rate,
           f"V3 扁平报文不应改写下行采样率: {v3.output_sample_rate}")
    # ③ 非白名单采样率不得带偏：保留默认
    bad = SessionState.create("qwen3-omni-plus-realtime", cfg.model, cfg.vad)
    bad.merge({"audio": {"input": {"format": {"sample_rate": 12345}}}}, cfg.model)
    expect(bad.input_sample_rate == cfg.model.input_sample_rate,
           f"非白名单采样率被误采纳: {bad.input_sample_rate}")


@check
def check_tools_conversion() -> None:
    """Realtime 扁平工具定义 → Chat Completions 嵌套结构，否则推理服务直接忽略工具"""
    converted = realtime_tools_to_chat(JAVA_SESSION_UPDATE["session"]["tools"])
    expect(len(converted) == 1, f"工具数量不符: {converted}")
    function = converted[0].get("function") or {}
    expect(function.get("name") == "query_order", f"工具名丢失: {converted[0]}")
    expect(function.get("parameters", {}).get("required") == ["order_id"], "工具参数 schema 丢失")
    already = realtime_tools_to_chat(converted)
    expect(already == converted, "已转换结构被二次包装")


@check
def check_benign_cancel_error() -> None:
    """Java isBenignCancelError 只认 param=response.cancel + code=invalid_value，字段错一个就会杀通话"""
    error = events.benign_cancel_error().get("error") or {}
    expect(error.get("param") == "response.cancel", f"error.param 不符: {error}")
    expect(error.get("code") == "invalid_value", f"error.code 不符: {error}")


@check
def check_verbatim_prefix() -> None:
    """speakText 前缀必须被识别为「原文朗读」，普通指令则不能误判"""
    cfg = load_config()

    class _Stub:
        def __init__(self) -> None:
            self._cfg = cfg

    stub = _Stub()
    expect(OmniSession._split_verbatim(stub, SPEAK_PREFIX + "感谢您的来电，再见。") == "感谢您的来电，再见。",
           "speakText 前缀未被识别，挂机结束语会被模型改写")
    expect(OmniSession._split_verbatim(stub, SPEAK_PREFIX) is None, "只有前缀没有正文时应回退到指令模式")
    expect(OmniSession._split_verbatim(stub, "请引导用户核实身份") is None, "普通指令被误判为原文朗读")
    expect(OmniSession._split_verbatim(stub, None) is None, "空指令应返回 None")


# ─────────────────────────── VAD ───────────────────────────


@check
def check_vad_turn_events() -> None:
    """Java 强依赖 speech_started/speech_stopped，此处验证能量引擎在合成语音上能稳定成轮"""
    params = TurnDetection(threshold=0.5, silence_duration_ms=700, prefix_padding_ms=300)
    turn = TurnDetector(create_detector(IN_RATE, "energy", 0.5, energy_threshold=420),
                        IN_RATE, params, min_speech_ms=250)
    got = turn.feed(tone(600, IN_RATE)) + turn.feed(silence(1000, IN_RATE))
    kinds = [e.kind for e in got]
    expect(kinds == ["start", "stop"], f"轮次事件序列不符: {kinds}")
    stop = got[1]
    expect(bool(stop.pcm) and len(stop.pcm) >= audio_util.bytes_for_ms(500, IN_RATE),
           f"一句话 PCM 过短: {len(stop.pcm or b'')} 字节")
    expect(stop.at_ms > got[0].at_ms, "stop 的时间轴位置应晚于 start")
    turn.close()


@check
def check_vad_drops_short_blip() -> None:
    """短于 min_speech_ms 的脉冲按噪声丢弃，避免咳嗽/敲击造成误打断"""
    params = TurnDetection(threshold=0.5, silence_duration_ms=700, prefix_padding_ms=0)
    turn = TurnDetector(create_detector(IN_RATE, "energy", 0.5, energy_threshold=420),
                        IN_RATE, params, min_speech_ms=250)
    got = turn.feed(tone(120, IN_RATE)) + turn.feed(silence(1000, IN_RATE))
    expect("stop" not in [e.kind for e in got], f"短脉冲未被丢弃: {[e.kind for e in got]}")
    turn.close()


@check
def check_vad_shared_detector_isolation() -> None:
    """共享检测器 + 每帧复位隐状态：两会话交替投喂不得互相污染"""
    params = TurnDetection(threshold=0.5, silence_duration_ms=700, prefix_padding_ms=300)
    detector = create_detector(IN_RATE, "energy", 0.5, energy_threshold=420)
    a = TurnDetector(detector, IN_RATE, params, min_speech_ms=250)
    b = TurnDetector(detector, IN_RATE, params, min_speech_ms=250)
    speech, quiet = tone(600, IN_RATE), silence(1000, IN_RATE)
    got_a = a.feed(speech) + a.feed(quiet)
    got_b = b.feed(speech) + b.feed(quiet)
    expect([e.kind for e in got_a] == ["start", "stop"], f"会话 A 成轮失败: {[e.kind for e in got_a]}")
    expect([e.kind for e in got_b] == ["start", "stop"], f"会话 B 受会话 A 状态污染: {[e.kind for e in got_b]}")
    a.close()
    expect(b.feed(tone(60, IN_RATE)) is not None, "close() 误关闭了共享检测器")
    b.close()


@check
def check_vad_no_orphan_start_on_blip() -> None:
    """短毛刺不得触发 speech_started：破坏性打断发生在 start 而非 stop

    内网日志里大量"用户打断"后紧跟一句垃圾转写（"Okay."/"看就。"/"ant"），
    实为回声/噪声碎片。旧实现 start 仅需 2 帧(≈60ms)即发，砍掉响应后又因语音过短
    无法成轮，形成"空打断"。现在 start 与 min_speech_ms 同源，短毛刺根本不发起说。
    """
    params = TurnDetection(threshold=0.5, silence_duration_ms=700, prefix_padding_ms=300)
    turn = TurnDetector(create_detector(IN_RATE, "energy", 0.5, energy_threshold=420),
                        IN_RATE, params, min_speech_ms=250)
    got = turn.feed(tone(120, IN_RATE)) + turn.feed(silence(1000, IN_RATE))
    kinds = [e.kind for e in got]
    expect("start" not in kinds, f"短毛刺误触发 speech_started(破坏性打断): {kinds}")
    expect("stop" not in kinds, f"短毛刺不应成轮: {kinds}")
    turn.close()


@check
def check_vad_start_fires_on_sustained_speech() -> None:
    """持续语音必须正常起说：抬高门槛不能误伤真实用户开口"""
    params = TurnDetection(threshold=0.5, silence_duration_ms=700, prefix_padding_ms=300)
    turn = TurnDetector(create_detector(IN_RATE, "energy", 0.5, energy_threshold=420),
                        IN_RATE, params, min_speech_ms=250)
    got = turn.feed(tone(600, IN_RATE)) + turn.feed(silence(1000, IN_RATE))
    kinds = [e.kind for e in got]
    expect(kinds == ["start", "stop"], f"持续语音未能正常成轮: {kinds}")
    turn.close()


@check
def check_vad_barge_in_guard_suppresses_echo() -> None:
    """播放期护栏：中等时长回声碎片不触发打断，真实抢话(长句)仍能触发

    对应日志中 390~810ms 的垃圾句（回声）与 >2000ms 的真实抢话（"不是说了被打断了"）。
    """
    params = TurnDetection(threshold=0.5, silence_duration_ms=700, prefix_padding_ms=300)

    def _fire(burst_ms: int) -> bool:
        turn = TurnDetector(create_detector(IN_RATE, "energy", 0.5, energy_threshold=420),
                            IN_RATE, params, min_speech_ms=250, barge_in_min_speech_ms=600)
        turn.set_barge_in_guard(True)  # 模拟机器人正在播放
        got = turn.feed(tone(burst_ms, IN_RATE)) + turn.feed(silence(400, IN_RATE))
        turn.close()
        return "start" in [e.kind for e in got]

    expect(not _fire(400), "播放期 400ms 回声碎片误触发了打断")
    expect(_fire(1000), "播放期 1000ms 真实抢话未能触发打断")


@check
def check_webrtc_aggressiveness_monotonic() -> None:
    """webrtc 激进度必须随阈值单调递增（阈值越高→过滤越严）

    回归保护：映射一旦写反，"调高阈值抑制误触发"反而会放宽检测，重现内网误打断。
    """
    modes = [WebRtcDetector._aggressiveness(t) for t in (0.2, 0.4, 0.5, 0.7, 0.9)]  # noqa: SLF001
    expect(modes == sorted(modes), f"激进度未随阈值单调递增: {modes}")
    expect(len(set(modes)) > 1, f"激进度未区分阈值档位: {modes}")
    expect(WebRtcDetector._aggressiveness(0.5) >= 2, "阈值 0.5 应至少映射到 mode 2(偏严)")  # noqa: SLF001


# ─────────────────────────── 对话历史 ───────────────────────────


@check
def check_history_compaction_and_instructions() -> None:
    cfg = load_config()
    history = ConversationHistory(HistoryConfig(max_turns=16, keep_user_audio=False))
    part = {"type": "audio_url", "audio_url": {"url": "data:audio/wav;base64,AAAA"}}
    history.add_user_audio(part, "第一句话")
    history.add_assistant_text("第一次回复")
    history.add_user_audio(part, "第二句话")

    built = history.build("你是坐席。", "请引导用户核实身份")
    expect(built[0] == {"role": "system", "content": "你是坐席。"}, "系统提示词必须在首位")
    expect(built[-1] == {"role": "system", "content": "请引导用户核实身份"},
           "单轮指令必须追加在末尾（贴近生成点，指令遵循度最高）")
    first_user = next(m for m in built if m.get("role") == "user")
    expect(first_user["content"] == "第一句话", "旧轮用户音频未压缩为转写文本，长通话会持续膨胀")
    expect(all("_transcript" not in m and "_has_audio" not in m for m in built),
           "内部私有字段泄漏到模型输入")
    expect(history.last_user_transcript() == "第二句话",
           f"当前轮转写读取失败: {history.last_user_transcript()!r}")


@check
def check_history_keeps_tool_pairs_together() -> None:
    """裁剪必须保证 assistant.tool_calls 与其 tool 结果不被拆散，否则推理服务直接 400"""
    history = ConversationHistory(HistoryConfig(max_turns=1, keep_user_audio=False))
    history.add_user_text("查一下订单")
    history.add_assistant_tool_calls([ToolCallRecord(call_id="c1", name="query_order", arguments="{}")])
    history.add_tool_result("c1", '{"status":"shipped"}', "query_order")
    history.add_assistant_text("您的订单已发货")
    history.add_user_text("谢谢")
    built = history.build("你是坐席。")
    roles = [m.get("role") for m in built]
    expect("tool" not in roles or "assistant" in roles, f"tool 结果失去配对的 assistant 消息: {roles}")
    if "tool" in roles:
        expect(roles.index("assistant") < roles.index("tool"), "tool 结果出现在 assistant.tool_calls 之前")


# ─────────────────────────── 后端 SSE 解析 ───────────────────────────


def _parse(obj: Dict[str, Any]) -> List[Any]:
    """构造一个后端实例执行单次解析；httpx 客户端在本进程内立即释放"""
    backend = OpenAiHttpBackend(load_config())
    try:
        return backend._parse_chunk(obj, _StreamState())  # noqa: SLF001 - 白盒校验解析契约
    finally:
        try:
            asyncio.get_event_loop().run_until_complete(backend.close())
        except RuntimeError:
            asyncio.new_event_loop().run_until_complete(backend.close())


@check
def check_openai_two_choices() -> None:
    """vLLM-Omni 形态：文本在 choices[0]、音频在 choices[1] 且为完整 WAV

    只解析 choices[0] 会「有文字没声音」，且音频对象自带的 transcript 与文本重复会使转写翻倍。
    """
    pcm = tone(200, OUT_RATE)
    obj = {
        "choices": [
            {"index": 0, "message": {"role": "assistant", "content": "您好，请问有什么可以帮您"},
             "finish_reason": "stop"},
            {"index": 1,
             "message": {"role": "assistant", "content": None,
                         "audio": {"data": audio_util.b64_encode(audio_util.wav_wrap(pcm, OUT_RATE)),
                                   "transcript": "您好，请问有什么可以帮您",
                                   "sample_rate_hz": OUT_RATE}},
             "finish_reason": "stop"},
        ],
        "usage": {"prompt_tokens": 128, "completion_tokens": 32},
    }
    chunks = _parse(obj)
    kinds = [c.kind for c in chunks]
    texts = [c.text for c in chunks if c.kind == KIND_TEXT]
    audios = [c for c in chunks if c.kind == KIND_AUDIO]
    expect(texts == ["您好，请问有什么可以帮您"], f"文本重复或丢失: {texts}")
    expect(len(audios) == 1, f"音频应恰好一份(第二个 choice), 实际 {len(audios)}: {kinds}")
    expect(audios[0].audio == pcm, "音频未剥掉 WAV 头，Java 侧会先播出一声爆音")
    expect(audios[0].sample_rate == OUT_RATE, f"音频采样率取值错误: {audios[0].sample_rate}")
    expect(kinds.count(KIND_FINISH) == 1, f"多 choice 的终因应只上报一次: {kinds}")
    expect(chunks[-1].kind == KIND_USAGE, "usage 必须保留（计费与限流诊断依赖）")


@check
def check_openai_streaming_single_choice() -> None:
    """OpenAI 原生流式形态：裸 PCM 直挂 delta.audio.data，不得被 WAV 解包破坏"""
    pcm = tone(100, OUT_RATE)
    chunks = _parse({"choices": [{"index": 0, "delta": {"audio": {"data": audio_util.b64_encode(pcm)}}}]})
    audios = [c for c in chunks if c.kind == KIND_AUDIO]
    expect(len(audios) == 1 and audios[0].audio == pcm, "裸 PCM 流式分片被误处理")
    expect(audios[0].sample_rate == OUT_RATE, f"缺省采样率应为协议约定的 {OUT_RATE}")


@check
def check_openai_streaming_continuation_chunk() -> None:
    """流式续片不带 RIFF 头，必须原样透传"""
    tail = tone(100, OUT_RATE)
    chunks = _parse({"choices": [{"index": 0, "delta": {"audio": {"data": audio_util.b64_encode(tail)}}}]})
    audios = [c for c in chunks if c.kind == KIND_AUDIO]
    expect(audios[0].audio == tail, "无头分片被丢弃或截断")


@check
def check_openai_modality_audio_in_content() -> None:
    """自部署 vLLM-Omni 非标准形态：顶层 modality="audio"，Base64 WAV 放在 delta.content

    复现内网日志故障（文本=111220字/音频=0字节）：若不读 modality 而把 content 当文本，
    整段 Base64 WAV 会被当文本下发（无声）并污染历史，导致下一轮 token 超限。4 项契约：
    音频被当音频而非文本、剔掉 RIFF 头、采样率取自 WAV fmt、文本增量为空。
    """
    pcm = tone(200, OUT_RATE)
    wav_b64 = audio_util.b64_encode(audio_util.wav_wrap(pcm, OUT_RATE))
    obj = {
        "choices": [{"index": 0, "delta": {"role": "assistant", "content": wav_b64},
                     "finish_reason": "stop"}],
        "usage": {"prompt_tokens": 1920, "total_tokens": 1920},
        "modality": "audio",
    }
    chunks = _parse(obj)
    audios = [c for c in chunks if c.kind == KIND_AUDIO]
    texts = [c.text for c in chunks if c.kind == KIND_TEXT]
    expect(len(audios) == 1, f"modality=audio 帧未产出音频: {[c.kind for c in chunks]}")
    expect(audios[0].audio == pcm, "音频未剥掉 RIFF 头，Java 侧会先播一声爆音")
    expect(audios[0].sample_rate == OUT_RATE, f"采样率未取自 WAV fmt: {audios[0].sample_rate}")
    expect(not any(t.startswith("UklGR") for t in texts), f"Base64 WAV 泄露到文本载体: {texts}")


@check
def check_openai_content_riff_magic_fallback() -> None:
    """兜底魔数：即使上游漏发 modality，content 以 UklGR（Base64 "RIFF"）开头仍应当作音频"""
    pcm = tone(120, OUT_RATE)
    wav_b64 = audio_util.b64_encode(audio_util.wav_wrap(pcm, OUT_RATE))
    # 故意不带 modality 字段，仅靠 RIFF 魔数识别
    chunks = _parse({"choices": [{"index": 0, "delta": {"content": wav_b64}, "finish_reason": "stop"}]})
    audios = [c for c in chunks if c.kind == KIND_AUDIO]
    texts = [c.text for c in chunks if c.kind == KIND_TEXT]
    expect(len(audios) == 1 and audios[0].audio == pcm, f"RIFF 魔数兜底未生效: {[c.kind for c in chunks]}")
    expect(not texts, f"RIFF 开头的 content 不得当文本下发: {texts}")


@check
def check_openai_modality_text_stays_text() -> None:
    """modality="text" 时 delta.content 仍走文本通道，不得因新增分流逻辑而误判为音频"""
    chunks = _parse({"choices": [{"index": 0, "delta": {"content": " songwriter"}}], "modality": "text"})
    texts = [c.text for c in chunks if c.kind == KIND_TEXT]
    audios = [c for c in chunks if c.kind == KIND_AUDIO]
    expect(texts == [" songwriter"], f"普通文本帧被误处理: {texts}")
    expect(not audios, f"文本帧不得产出音频: {audios}")


@check
def check_openai_tool_calls_and_usage_only_frame() -> None:
    payload = {"choices": [{"index": 0, "delta": {"tool_calls": [
        {"index": 0, "id": "call_1", "type": "function",
         "function": {"name": "query_order", "arguments": '{"order_id":'}}]}, "finish_reason": None}]}
    chunks = _parse(payload)
    expect(len(chunks) == 1 and chunks[0].call_id == "call_1", f"工具调用增量解析错误: {chunks}")
    expect(chunks[0].name == "query_order" and chunks[0].arguments_delta == '{"order_id":',
           "工具名/参数增量丢失")
    # vLLM 在 stream_options.include_usage 下会补一个 choices 为空、只带 usage 的尾帧
    tail = _parse({"choices": [], "usage": {"total_tokens": 10}})
    expect([c.kind for c in tail] == [KIND_USAGE], f"空 choices 尾帧处理错误: {tail}")


@check
def check_tools_passthrough_gate() -> None:
    """工具透传开关：启用时透传 tools + tool_choice=auto；禁用时请求体不得残留任何工具字段"""
    cfg = load_config()
    backend = OpenAiHttpBackend(cfg)
    try:
        tools = [{"type": "function", "function": {"name": "hangup", "parameters": {"type": "object", "properties": {}}}}]
        request = TurnRequest(request_id="gate", model="m", messages=[], tools=tools, wants_audio=False)
        payload = backend._build_payload(request, stream=False)  # noqa: SLF001 - 白盒校验请求体契约
        expect(payload.get("tools") == tools and payload.get("tool_choice") == "auto",
               f"开关启用时应透传 tools 与 tool_choice=auto: {payload.get('tool_choice')!r}")
        cfg.backend.tools_enabled = False
        payload = backend._build_payload(request, stream=False)  # noqa: SLF001
        expect("tools" not in payload and "tool_choice" not in payload,
               f"开关禁用时不得出现工具相关字段: {sorted(payload)}")
    finally:
        try:
            asyncio.get_event_loop().run_until_complete(backend.close())
        except RuntimeError:
            asyncio.new_event_loop().run_until_complete(backend.close())


@check
def check_additional_information_voice_passthrough() -> None:
    """CustomVoice 音色/语言透传：顶层 additional_information 始终带 language=zh；
    有音色时带 speaker=request.voice（Java 透传值），音色为空时跳过 speaker 键（不下发无效参数）。"""
    backend = OpenAiHttpBackend(load_config())
    try:
        # 有声色：language + speaker 都在，speaker 取自 request.voice
        req = TurnRequest(request_id="voice", model="m", messages=[], voice="Ethan", wants_audio=True)
        info = backend._build_payload(req, stream=False).get("additional_information")  # noqa: SLF001 - 白盒校验请求体契约
        expect(isinstance(info, dict) and info.get("language") == "zh",
               f"additional_information.language 应固定为 zh: {info!r}")
        expect(info.get("speaker") == "Ethan", f"speaker 应透传 request.voice: {info!r}")
        # 音色为空且需合成音频（真实故障路径）：仍须带 language=zh，但不得出现 speaker 键
        req_blank = TurnRequest(request_id="novoice", model="m", messages=[], voice="", wants_audio=True)
        info_blank = backend._build_payload(req_blank, stream=False).get("additional_information")  # noqa: SLF001
        expect(info_blank.get("language") == "zh", f"空音色轮仍须下发 language=zh: {info_blank!r}")
        expect("speaker" not in info_blank, f"音色为空时不得下发 speaker 键: {info_blank!r}")
    finally:
        try:
            asyncio.get_event_loop().run_until_complete(backend.close())
        except RuntimeError:
            asyncio.new_event_loop().run_until_complete(backend.close())


@check
def check_audio_synth_param_injected() -> None:
    """音频合成参数：wants_audio 轮次注入 audio{voice,format=wav,language=zh}；单一注入块，
    format/language 为硬编码固定值；voice 为空回退默认音色；纯文本轮次(wants_audio=False)不得出现 audio 键。"""
    cfg = load_config()
    cfg.model.voice = "Chelsie"
    backend = OpenAiHttpBackend(cfg)
    try:
        # 有声色：audio.voice 取 request.voice，format=wav、language=zh
        req = TurnRequest(request_id="a1", model="m", messages=[], voice="Ethan", wants_audio=True)
        audio = backend._build_payload(req, stream=False).get("audio")  # noqa: SLF001 - 白盒校验请求体契约
        expect(audio == {"voice": "Ethan", "format": "wav", "language": "zh"}, f"audio 合成参数错误: {audio!r}")
        # 空音色：voice 回退默认(model.voice=Chelsie)，format/language 仍固定
        req_blank = TurnRequest(request_id="a2", model="m", messages=[], voice="", wants_audio=True)
        audio_blank = backend._build_payload(req_blank, stream=False).get("audio")  # noqa: SLF001
        expect(audio_blank == {"voice": "Chelsie", "format": "wav", "language": "zh"},
               f"空音色应回退默认 Chelsie 且 format=wav/language=zh: {audio_blank!r}")
        # 纯文本轮次（如 ASR 转写）：不得注入 audio
        req_text = TurnRequest(request_id="a3", model="m", messages=[], voice="Ethan", wants_audio=False)
        expect("audio" not in backend._build_payload(req_text, stream=False),  # noqa: SLF001
               "wants_audio=False 时不应下发 audio 合成参数")
    finally:
        try:
            asyncio.get_event_loop().run_until_complete(backend.close())
        except RuntimeError:
            asyncio.new_event_loop().run_until_complete(backend.close())


@check
def check_think_stripper_single_frame() -> None:
    """思考链完整落在单帧内：剥离后只保留正常文本"""
    s = _ThinkStripper()
    result = s.feed("Hello <think>world</think> Goodbye")
    result += s.flush()
    expect(result == "Hello  Goodbye", f"单帧剥离失败: {result!r}")


@check
def check_think_stripper_cross_frame() -> None:
    """思考链标签跨帧分割：必须正确拼接并剥离"""
    s = _ThinkStripper()
    parts = [
        s.feed("Hello <thi"),
        s.feed("nk>reasoning content</thi"),
        s.feed("nk>Goodbye"),
        s.flush(),
    ]
    result = "".join(parts)
    expect(result == "Hello Goodbye", f"跨帧剥离失败: {result!r}")


@check
def check_think_stripper_multiline() -> None:
    """模拟真实日志中的多行思考链（英文推理 + 换行 + 中文回复）"""
    s = _ThinkStripper()
    raw = (
        "<think>\n"
        "Got it, let's tackle the problem. First, the user wants me to transcribe...\n"
        "</think>\n\n"
        "喂, 你好, 能听听好吗?"
    )
    # 模拟流式分片：每 20 字符一帧
    parts = []
    for i in range(0, len(raw), 20):
        parts.append(s.feed(raw[i:i + 20]))
    parts.append(s.flush())
    result = "".join(parts)
    expect(result == "\n\n喂, 你好, 能听听好吗?", f"多行思考链剥离失败: {result!r}")
    expect("<think>" not in result and "</think>" not in result, "剥离后仍残留标签")
    expect("Got it" not in result, "剥离后仍残留推理内容")


@check
def check_think_stripper_no_think() -> None:
    """无思考链时透明传输，不得截断任何字符"""
    s = _ThinkStripper()
    text = "您好，请问有什么可以帮您？"
    result = s.feed(text) + s.flush()
    expect(result == text, f"无思考链时被误截: {result!r}")


@check
def check_think_stripper_unclosed() -> None:
    """思考链未闭合（流中断）：冲刷时丢弃缓冲区，不泄漏半截标签"""
    s = _ThinkStripper()
    result = s.feed("Hello <think>reasoning...")
    result += s.flush()
    expect(result == "Hello ", f"未闭合思考链泄漏: {result!r}")


@check
def check_think_stripper_in_sse_parse() -> None:
    """SSE 解析层集成验证：含思考链的 delta.content 经 _push_text 后只产出干净文本"""
    state = _StreamState()
    backend = OpenAiHttpBackend(load_config())
    try:
        out: List[Any] = []
        # 模拟两帧 SSE delta：第一帧带 <think> 开头，第二帧带结尾 + 正常文本
        backend._push_text(out, "<think>reasoning", "content", state)  # noqa: SLF001
        backend._push_text(out, "</think>\n\n您好", "content", state)  # noqa: SLF001
        # 冲刷
        flushed = state.think_stripper.flush()
        if flushed:
            out.append(type(out[0])(kind=KIND_TEXT, text=flushed) if out else None)
        texts = [c.text for c in out if c is not None and c.kind == KIND_TEXT]
        combined = "".join(texts)
        expect("<think>" not in combined, f"SSE 解析后仍含思考链标签: {combined!r}")
        expect("reasoning" not in combined, f"SSE 解析后仍含推理内容: {combined!r}")
        expect("您好" in combined, f"SSE 解析后正常文本丢失: {combined!r}")
    finally:
        try:
            asyncio.get_event_loop().run_until_complete(backend.close())
        except RuntimeError:
            asyncio.new_event_loop().run_until_complete(backend.close())


@check
def check_env_overrides() -> None:
    """环境变量覆盖：docker run / systemd 全靠 ``V3WS_*`` 下发配置，JSON 容器值也必须能解析"""
    overrides = {
        "V3WS_SERVER__PORT": "18099",
        "V3WS_BACKEND__PROVIDER": "mock",
        "V3WS_BACKEND__BASE_URL": "http://10.9.8.7:8091/v1",
        "V3WS_OUTPUT__PACING_ENABLED": "false",
        "V3WS_BACKEND__TOOLS_ENABLED": "false",
        "V3WS_MODEL__DEFAULT_MODEL": "qwen3-omni",
        "V3WS_BACKEND__EXTRA_BODY": '{"chat_template_kwargs":{"enable_thinking":false}}',
        "V3WS_ANNOUNCE__VERBATIM_PREFIXES": '["系统播报：", "原文朗读："]',
    }
    saved = {key: os.environ.get(key) for key in overrides}
    try:
        os.environ.update(overrides)
        cfg = load_config()
        expect(cfg.server.port == 18099, f"整型覆盖失败: {cfg.server.port!r}")
        expect(cfg.backend.provider == "mock", f"字符串覆盖失败: {cfg.backend.provider!r}")
        expect(cfg.backend.base_url == "http://10.9.8.7:8091/v1", f"URL 覆盖失败: {cfg.backend.base_url!r}")
        expect(cfg.output.pacing_enabled is False, f"布尔覆盖失败: {cfg.output.pacing_enabled!r}")
        expect(cfg.backend.tools_enabled is False, f"工具透传开关覆盖失败: {cfg.backend.tools_enabled!r}")
        # 客户端模型名一律被忽略：无论 Java 传来什么，resolve() 恒等于 default_model（此处覆盖为 qwen3-omni）
        expect(cfg.model.default_model == "qwen3-omni", f"字符串覆盖失败: {cfg.model.default_model!r}")
        expect(cfg.model.resolve("qwen3-omni-flash-realtime") == "qwen3-omni"
               and cfg.model.resolve("任意未知模型名") == "qwen3-omni",
               f"resolve 未忽略客户端名: {cfg.model.resolve('qwen3-omni-flash-realtime')!r}")
        # JSON 字典字段（extra_body）仍须能被环境变量覆盖解析
        expect(cfg.backend.extra_body == {"chat_template_kwargs": {"enable_thinking": False}},
               f"JSON 字典覆盖失败: {cfg.backend.extra_body!r}")
        expect(cfg.announce.verbatim_prefixes == ["系统播报：", "原文朗读："],
               f"JSON 数组覆盖失败: {cfg.announce.verbatim_prefixes!r}")

        # 非法 JSON 必须报错而不能静默忽略：否则容器型配置写错会被悄悄丢弃、退化成危险的默认值
        os.environ["V3WS_ANNOUNCE__VERBATIM_PREFIXES"] = "系统播报：,原文朗读："
        try:
            load_config()
        except ValueError:
            pass
        else:
            raise AssertionError("非法 JSON 的环境变量被静默接受")
    finally:
        for key, value in saved.items():
            if value is None:
                os.environ.pop(key, None)
            else:
                os.environ[key] = value


def main() -> int:
    failed: List[str] = []
    for name, fn in _CHECKS:
        try:
            fn()
        except Exception as exc:  # noqa: BLE001 - 逐项隔离，一次跑完全部
            failed.append(name)
            print(f"[FAIL] {name}: {type(exc).__name__}: {exc}")
        else:
            print(f"[ ok ] {name}")
    print("-" * 60)
    print(f"共 {len(_CHECKS)} 项, 通过 {len(_CHECKS) - len(failed)} 项, 失败 {len(failed)} 项")
    if failed:
        print("失败项: " + ", ".join(failed))
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main())
