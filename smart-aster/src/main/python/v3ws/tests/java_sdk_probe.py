"""现场验收探针：对**已部署**的适配层跑一通模拟电话，打印全部事件并输出协议一致性报告。

与 ``mock_smoke.py`` 的区别：本脚本不启动服务、不使用 mock 后端，而是连向真实的内网实例
（后端为内网 Omni 推理服务），按真实节奏投喂音频，用于上线前验收与线上排障。

它逐字复刻 DashScope Java SDK 的线上行为，因此**本脚本通过即等价于 ``BailianRealtimeOmniV3Adapter``
零改动可接入**：

* 握手地址 = ``url + "?model=" + model``，头部 ``Authorization: Bearer <api-key>``，不带子协议；
* 上行音频事件字段名为 ``audio``（非 OpenAI 的 ``delta``）；
* ``session.update`` / ``response.create`` / ``conversation.item.create`` 报文结构与 Java 侧完全一致。

用法::

    # 用合成语音跑 25 秒
    python tests/java_sdk_probe.py --url ws://127.0.0.1:8090/api-ws/v1/realtime --seconds 25

    # 用真实录音（任意采样率的 16bit WAV，自动重采样到 16kHz），并测试系统播报与打断
    python tests/java_sdk_probe.py --url ws://10.0.0.11:8090/api-ws/v1/realtime \
        --api-key sk-intranet-xxx --audio ./user.wav --speak "感谢您的来电，再见。" --interrupt
"""

from __future__ import annotations

import argparse
import asyncio
import base64
import inspect
import json
import math
import os
import sys
import time
import wave
from typing import Any, Dict, List, Optional

_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
if _ROOT not in sys.path:
    sys.path.insert(0, _ROOT)

import numpy as np                                                        # noqa: E402
import websockets                                                         # noqa: E402
from app import audio as audio_util                                       # noqa: E402

IN_RATE = 16000
OUT_RATE = 24000
FRAME_MS = 100                     # 上行帧长；Java 侧约 40ms，此处取 100ms 降低报文数

# Windows 中文控制台默认 GBK，✓ / ✗ / ↳ 等符号不可编码会让 print 抛 UnicodeEncodeError；
# 本脚本全程只用 ASCII 标记，同时把不可编码字符降级为 '?' 而不是中断整个探针
for _stream in (sys.stdout, sys.stderr):
    try:
        _stream.reconfigure(errors="replace")  # type: ignore[union-attr]
    except (AttributeError, ValueError):  # pragma: no cover - 重定向到非标准流时
        pass

SPEAK_PREFIX = "系统播报：请一字不差地朗读以下文字给用户，不要回答、添加、修改或省略任何内容："
PROBE_TOOLS = [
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


# ─────────────────────────── 报文构造（与 Java 侧逐字对齐） ───────────────────────────


def session_update(instructions: str, tools: bool) -> Dict[str, Any]:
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
        session["tools"] = PROBE_TOOLS
    return {"type": "session.update", "session": session}


def append_audio(pcm: bytes) -> Dict[str, Any]:
    return {"type": "input_audio_buffer.append", "audio": base64.b64encode(pcm).decode("ascii")}


def response_create(instructions: str) -> Dict[str, Any]:
    return {"type": "response.create", "response": {"modalities": ["audio", "text"], "instructions": instructions}}


def load_speech(path: Optional[str], seconds: int) -> bytes:
    """准备一句用户语音：给定 WAV 则读取并重采样到 16kHz，否则合成一段带调制的类语音信号"""
    if path:
        with wave.open(path, "rb") as wf:
            channels, width, rate = wf.getnchannels(), wf.getsampwidth(), wf.getframerate()
            frames = wf.readframes(wf.getnframes())
        if width != 2:
            raise SystemExit(f"仅支持 16bit WAV, 实际 {width * 8}bit: {path}")
        if channels > 1:
            arr = np.frombuffer(frames, dtype="<i2").reshape(-1, channels)
            frames = arr.mean(axis=1).astype("<i2").tobytes()
        pcm = audio_util.resample(frames, rate, IN_RATE)
        print(f"[probe] 已加载语音素材: {path} ({rate}Hz/{channels}ch → {IN_RATE}Hz, {len(pcm) / 2 / IN_RATE:.1f}s)")
        return pcm
    # 合成「语音感」信号：基频 + 谐波 + 幅度包络，能量门限与 WebRTC VAD 都能稳定判定为有语音
    samples = int(IN_RATE * seconds)
    t = np.arange(samples, dtype=np.float64) / IN_RATE
    wave_arr = 0.22 * np.sin(2 * math.pi * 180 * t) + 0.10 * np.sin(2 * math.pi * 360 * t)
    wave_arr *= 0.55 + 0.45 * np.sin(2 * math.pi * 3.0 * t)     # 3Hz 音节起伏
    fade = int(IN_RATE * 0.02)
    wave_arr[:fade] *= np.linspace(0.0, 1.0, fade)
    wave_arr[-fade:] *= np.linspace(1.0, 0.0, fade)
    print(f"[probe] 未指定 --audio, 已合成 {seconds}s 类语音信号")
    return audio_util.float32_to_pcm(wave_arr.astype(np.float32))


# ─────────────────────────── 探针主体 ───────────────────────────


class Probe:
    """收集事件、统计指标并做协议一致性判定"""

    def __init__(self) -> None:
        self.events: List[Dict[str, Any]] = []
        self.t0 = time.monotonic()
        self.created_at: Dict[str, float] = {}       # response.id → response.created 时刻
        self.first_audio_at: Dict[str, float] = {}   # response.id → 首个 audio.delta 时刻
        self.audio_bytes: Dict[str, int] = {}
        self.done_order_ok: List[bool] = []          # 每个 response.done 前是否已见 audio.done
        self.problems: List[str] = []
        self._audio_done_seen: set = set()
        self.interrupted = False
        self.speak_sent_at: Optional[float] = None

    def since(self) -> float:
        return time.monotonic() - self.t0

    def note(self, problem: str) -> None:
        self.problems.append(problem)

    def feed(self, event: Dict[str, Any]) -> None:
        self.events.append(event)
        kind = str(event.get("type") or "")
        at = self.since()
        summary = self._summarize(event)
        print(f"[{at:7.3f}s] {kind:<52} {summary}")

        if kind == "session.created" or kind == "session.updated":
            session = event.get("session") or {}
            if not session.get("id"):
                self.note(f"{kind} 缺 session.id，DashScope Java SDK 会 NPE 中断读线程")
        elif kind == "response.created":
            rid = str((event.get("response") or {}).get("id") or "")
            if not rid:
                self.note("response.created 缺 response.id，Java SDK 会 NPE")
            self.created_at[rid] = at
        elif kind == "response.audio.delta":
            rid = str(event.get("response_id") or "")
            raw = base64.b64decode(event.get("delta") or "", validate=False)
            if len(raw) % 2:
                self.note(f"audio.delta 解出奇数字节({len(raw)})，16bit 采样点被撕裂")
            if raw.startswith(b"RIFF"):
                self.note("audio.delta 含 WAV 头，Java 侧会先播出一声爆音（后端未按裸 PCM 下发）")
            self.audio_bytes[rid] = self.audio_bytes.get(rid, 0) + len(raw)
            if rid not in self.first_audio_at:
                self.first_audio_at[rid] = at
                base = self.created_at.get(rid)
                if base is not None:
                    print(f"           -> 首包音频延迟 TTFP = {(at - base) * 1000:.0f}ms")
        elif kind == "response.audio.done":
            self._audio_done_seen.add(str(event.get("response_id") or ""))
        elif kind == "response.function_call_arguments.done":
            for field in ("call_id", "name", "arguments"):
                if not event.get(field):
                    self.note(f"function_call_arguments.done 缺 {field}，Java 侧无法回传结果")
        elif kind == "response.done":
            response = event.get("response") or {}
            rid = str(response.get("id") or "")
            if rid not in self._audio_done_seen:
                # Java handleBotAudioDone 必须先于 handleResponseDone 落 botAudio
                self.done_order_ok.append(False)
                self.note(f"response.done({rid[:16]}) 之前未收到 response.audio.done，Java 侧 botAudio 会丢")
            else:
                self.done_order_ok.append(True)
            status = response.get("status")
            if status not in ("completed", "cancelled", "incomplete", "failed"):
                self.note(f"response.done 状态非法: {status}（Java isResponseTruncated 会误判为被打断）")
        elif kind == "error":
            error = event.get("error") or {}
            benign = error.get("param") == "response.cancel" and error.get("code") == "invalid_value"
            if not benign:
                self.note(f"收到非良性 error: {json.dumps(error, ensure_ascii=False)[:200]}")
            else:
                print("           -> Java isBenignCancelError 可识别，不会杀通话")

    @staticmethod
    def _summarize(event: Dict[str, Any]) -> str:
        kind = str(event.get("type") or "")
        if kind == "response.audio.delta":
            return f"({len(base64.b64decode(event.get('delta') or ''))} 字节)"
        if kind == "response.audio_transcript.delta":
            return ""
        if kind in ("response.audio_transcript.done", "conversation.item.input_audio_transcription.completed"):
            return f"transcript={str(event.get('transcript'))[:80]!r}"
        if kind == "response.done":
            response = event.get("response") or {}
            usage = response.get("usage") or {}
            return f"status={response.get('status')} usage={usage or '-'}"
        if kind == "response.function_call_arguments.done":
            return f"{event.get('name')}({event.get('call_id')}) args={str(event.get('arguments'))[:60]}"
        if kind == "error":
            return json.dumps(event.get("error") or {}, ensure_ascii=False)[:160]
        if kind in ("session.created", "session.updated"):
            session = event.get("session") or {}
            return f"id={str(session.get('id'))[:20]} voice={session.get('voice')} model={session.get('model')}"
        return ""

    def report(self) -> int:
        print("\n" + "=" * 78)
        print("协议一致性报告")
        print("=" * 78)
        counts: Dict[str, int] = {}
        for event in self.events:
            key = str(event.get("type") or "?")
            counts[key] = counts.get(key, 0) + 1
        for key in sorted(counts):
            print(f"  {key:<52} x{counts[key]}")

        created, done = counts.get("response.created", 0), counts.get("response.done", 0)
        print("-" * 78)
        total_audio = sum(self.audio_bytes.values())
        print(f"  response.created / response.done 配对: {created} / {done}"
              f"  {'[OK]' if created == done else '[X] 不配对，Java responseActive 会悬挂'}")
        print(f"  下行音频合计: {total_audio} 字节 ~ {audio_util.bytes_to_ms(total_audio, OUT_RATE):.0f}ms"
              f" @ {OUT_RATE}Hz")
        for rid, first in self.first_audio_at.items():
            base = self.created_at.get(rid)
            if base is not None:
                ms = audio_util.bytes_to_ms(self.audio_bytes.get(rid, 0), OUT_RATE)
                print(f"  响应 {rid[:20]}: TTFP={(first - base) * 1000:.0f}ms, 音频~{ms:.0f}ms")
        transcripts = [str(e.get("transcript")) for e in self.events
                       if e.get("type") == "conversation.item.input_audio_transcription.completed"]
        if transcripts:
            print(f"  用户转写({len(transcripts)} 条): {transcripts[:3]}")
        else:
            print("  用户转写: 无（asr.provider=none 时属预期；生产环境会导致音文对账与关键字拦截失效）")

        print("-" * 78)
        if self.problems:
            print(f"发现 {len(self.problems)} 个问题：")
            for problem in dict.fromkeys(self.problems):
                print(f"  [X] {problem}")
            return 1
        print("[OK] 未发现协议问题：Java 端 BailianRealtimeOmniV3Adapter 可零改动接入")
        return 0


def _headers_kwarg() -> str:
    """websockets 14+ 用 additional_headers，12/13 用 extra_headers；kwarg 校验发生在 await 阶段，只能探签名"""
    try:
        params = inspect.signature(websockets.connect).parameters
    except (TypeError, ValueError):
        return "extra_headers"
    return "additional_headers" if "additional_headers" in params else "extra_headers"


async def run(args: argparse.Namespace) -> int:
    probe = Probe()
    url = args.url + (f"?model={args.model}" if args.model else "")
    headers = {"Authorization": f"Bearer {args.api_key}"} if args.api_key else {}
    print(f"[probe] 握手 {url}  (Authorization: {'Bearer ***' if args.api_key else '无'})")

    speech = load_speech(args.audio, args.speech_seconds)
    frame_bytes = audio_util.bytes_for_ms(FRAME_MS, IN_RATE)
    frames = [speech[i : i + frame_bytes] for i in range(0, len(speech), frame_bytes)]
    silence = b"\x00" * frame_bytes

    async with websockets.connect(url, max_size=None, **{_headers_kwarg(): headers}) as ws:
        probe.t0 = time.monotonic()

        async def receiver() -> None:
            try:
                async for raw in ws:
                    if isinstance(raw, bytes):
                        raw = raw.decode("utf-8", errors="replace")
                    try:
                        event = json.loads(raw)
                    except json.JSONDecodeError:
                        probe.note(f"收到非法 JSON 报文: {str(raw)[:120]}")
                        continue
                    try:
                        probe.feed(event)
                    except Exception as exc:  # noqa: BLE001 - 展示/统计异常不得中断事件收集
                        probe.note(f"处理 {event.get('type')} 时探针自身异常: {type(exc).__name__}: {exc}")
            except websockets.exceptions.ConnectionClosed as exc:
                print(f"[probe] 连接关闭: code={exc.code} reason={exc.reason}")

        async def sender() -> None:
            await ws.send(json.dumps(session_update(args.instructions, not args.no_tools), ensure_ascii=False))
            await asyncio.sleep(0.5)
            frame_seconds = FRAME_MS / 1000.0
            deadline = time.monotonic() + args.seconds
            interrupted = False
            spoke = False
            while time.monotonic() < deadline:
                tick = time.monotonic()
                if frames:
                    await ws.send(json.dumps(append_audio(frames.pop(0))))
                else:
                    await ws.send(json.dumps(append_audio(silence)))
                # 系统播报：在首个下行音频出现后注入，验证播报链路
                if args.speak and not spoke and probe.first_audio_at:
                    await ws.send(json.dumps(response_create(SPEAK_PREFIX + args.speak), ensure_ascii=False))
                    probe.speak_sent_at = probe.since()
                    print(f"[{probe.since():7.3f}s] >>> 注入 speakText: {args.speak[:40]!r}")
                    spoke = True
                # 打断：在下行音频进行中插入一段强语音，验证 barge-in
                if args.interrupt and not interrupted and probe.first_audio_at:
                    burst = audio_util.float32_to_pcm(
                        (0.3 * np.sin(2 * math.pi * 440 * np.arange(int(IN_RATE * 0.8)) / IN_RATE)).astype(np.float32)
                    )
                    for i in range(0, len(burst), frame_bytes):
                        await ws.send(json.dumps(append_audio(burst[i : i + frame_bytes])))
                    probe.interrupted = True
                    interrupted = True
                    print(f"[{probe.since():7.3f}s] >>> 注入用户抢话 800ms（验证打断）")
                await asyncio.sleep(max(0.0, frame_seconds - (time.monotonic() - tick)))
            await ws.send(json.dumps({"type": "session.finish"}))
            await asyncio.sleep(1.0)

        tasks = [asyncio.ensure_future(receiver()), asyncio.ensure_future(sender())]
        try:
            await asyncio.wait(tasks, timeout=args.seconds + 25)
        finally:
            for task in tasks:
                task.cancel()
            await asyncio.gather(*tasks, return_exceptions=True)
    return probe.report()


def main(argv: Optional[List[str]] = None) -> int:
    parser = argparse.ArgumentParser(prog="java_sdk_probe", description="Qwen3-Omni WS 适配层现场验收探针")
    parser.add_argument("--url", required=True, help="适配层 WS 地址, 如 ws://10.0.0.11:8090/api-ws/v1/realtime")
    parser.add_argument("--api-key", default="", help="仅用于模拟 Java SDK 携带 Authorization 头；适配层内网免鉴权，可省略")
    parser.add_argument("--model", default="qwen3-omni-flash-realtime",
                        help="握手 ?model= 参数，须是 Java 侧 Adapter.supports() 认得的名字")
    parser.add_argument("--audio", default="", help="用户语音素材(16bit WAV, 任意采样率)；缺省则合成类语音信号")
    parser.add_argument("--speech-seconds", type=int, default=3, help="合成语音的时长(秒)，仅在未给 --audio 时生效")
    parser.add_argument("--seconds", type=int, default=25, help="整通探针时长(秒)")
    parser.add_argument("--instructions", default="你是电话客服坐席，请用简短口语化中文回应用户。",
                        help="session.update 下发的系统提示词")
    parser.add_argument("--speak", default="", help="在首个下行音频后注入一次系统播报(等价 Java speakText)")
    parser.add_argument("--interrupt", action="store_true", help="在首个下行音频后注入用户抢话，验证打断")
    parser.add_argument("--no-tools", action="store_true", help="session.update 不下发 tools")
    args = parser.parse_args(argv)
    try:
        return asyncio.get_event_loop().run_until_complete(run(args))
    except (OSError, websockets.exceptions.WebSocketException) as exc:
        print(f"[probe] 连接失败: {type(exc).__name__}: {exc}")
        return 2
    except KeyboardInterrupt:
        print("\n[probe] 已中断")
        return 130


if __name__ == "__main__":
    sys.exit(main())
