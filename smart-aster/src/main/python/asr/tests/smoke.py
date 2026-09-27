"""ASR 适配层协议联调冒烟测试（mock 后端，无需 GPU / 无需真实模型）。

用途：在**不接内网 Qwen3-ASR** 的情况下，验证适配层对 Java 侧 ``DashScopeQwenAsrClient``
（百炼 Omni Realtime 语音识别协议）的时序与字段兼容性——这也是 Dockerfile ``COPY tests``
纳入镜像、供 CI 在容器内自检的脚本。

覆盖的关键契约：
  1. 握手后立即下发 ``session.created`` 且携带 ``session.id``（缺失会导致 Java SDK NPE）；
  2. ``session.update`` 回 ``session.updated``；
  3. 上行 ``input_audio_buffer.append``(Base64 PCM) 后，服务端 VAD 断句触发
     ``input_audio_buffer.speech_started``；
  4. 一句话结束回 ``conversation.item.input_audio_transcription.completed``（含 ``transcript``），
     这是 Java 侧判定识别结束、写入 MESSAGE 的唯一依据；
  5. ``session.finish`` 回 ``session.finished``，且**连接保持**（验证 Java 跨多次 process() 复用）。

运行：
    # 方式一：脚本自拉起 mock 后端服务（默认，端口自动分配）
    python tests/smoke.py

    # 方式二：连已运行的适配层（如 docker compose 起的真机 / mock 实例）
    ASR_SMOKE_URL="ws://127.0.0.1:8091/api-ws/v1/realtime?model=test" python tests/smoke.py

退出码 0=全部通过，非 0=失败（CI 可据此判定）。
"""

from __future__ import annotations

import array
import asyncio
import base64
import contextlib
import json
import math
import os
import socket
import sys
import threading
import time

# 让 `python tests/smoke.py` 直跑时也能解析 app.* 绝对导入（把包根 asr/ 加入 sys.path）
_PKG_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
if _PKG_ROOT not in sys.path:
    sys.path.insert(0, _PKG_ROOT)

# 与 Java 侧 DashScopeProperty.AsrOption.sampleRate 一致（电话 VoIP 默认 8000）
SAMPLE_RATE = 8000
# Java 侧每帧上送 3200 字节 PCM（见 DashScopeQwenAsrClient.process）
CHUNK_BYTES = 3200


# ─────────────────────────── 测试音频构造 ───────────────────────────


def make_pcm(sample_rate: int = SAMPLE_RATE, freq: int = 440,
             speech_ms: int = 700, silence_ms: int = 700, amplitude: int = 12000) -> bytes:
    """构造「一段正弦语音 + 一段静音」的 PCM16 单声道音频。

    正弦段用于触发能量 VAD 的起说确认（幅度足够高，RMS 远超门限）；静音段用于触发断句。
    mock 后端并不真正解码音频，故内容只需能让 VAD 判为「先说话、后静音」即可。
    """
    frames = array.array("h")  # 有符号 16bit
    n_speech = int(sample_rate * speech_ms / 1000)
    for i in range(n_speech):
        frames.append(int(amplitude * math.sin(2 * math.pi * freq * i / sample_rate)))
    frames.extend([0] * int(sample_rate * silence_ms / 1000))
    return frames.tobytes()


# ─────────────────────────── 客户端协议流程 ───────────────────────────


async def _recv_json(ws, timeout: float):
    raw = await asyncio.wait_for(ws.recv(), timeout=timeout)
    return json.loads(raw)


async def run_case(url: str) -> dict:
    """跑一遍完整识别流程，返回观测到的事件统计（断言失败抛 AssertionError）"""
    import websockets  # uvicorn[standard] 附带

    seen = {"speech_started": False, "transcription_text": False,
            "audio_committed": False, "transcript": None}

    # max_size=None：放开客户端接收帧上限，避免长转写/大 session 体被截断
    async with websockets.connect(url, max_size=None) as ws:
        # 1) session.created —— 必须携带 session.id，否则 Java SDK onMessage 取 id 会 NPE
        created = await _recv_json(ws, timeout=10)
        assert created.get("type") == "session.created", f"首帧应为 session.created, 实际={created.get('type')}"
        session_id = (created.get("session") or {}).get("id")
        assert session_id, "session.created 缺少 session.id（Java SDK 会 NPE）"

        # 2) session.update —— 缩短断句静音(300ms)以加速测试；Java 侧下发的是 800ms
        await ws.send(json.dumps({
            "type": "session.update",
            "session": {"turn_detection": {"type": "server_vad", "threshold": 0.3,
                                            "silence_duration_ms": 300, "prefix_padding_ms": 100}},
        }))
        updated = await _recv_json(ws, timeout=10)
        assert updated.get("type") == "session.updated", f"应回 session.updated, 实际={updated.get('type')}"

        # 3) 分帧上送音频（模拟 Java appendAudio：每帧 3200 字节 PCM，Base64 编码放 audio 字段）
        pcm = make_pcm()
        for i in range(0, len(pcm), CHUNK_BYTES):
            chunk = pcm[i:i + CHUNK_BYTES]
            await ws.send(json.dumps({"type": "input_audio_buffer.append",
                                       "audio": base64.b64encode(chunk).decode("ascii")}))
            await asyncio.sleep(0.005)

        # 4) 收集事件直到 completed（或超时）。顺序预期：
        #    speech_started → [transcription.text...] → speech_stopped → audio_committed → completed
        deadline = time.monotonic() + 15
        while time.monotonic() < deadline:
            msg = await _recv_json(ws, timeout=max(0.5, deadline - time.monotonic()))
            mtype = msg.get("type")
            if mtype == "input_audio_buffer.speech_started":
                seen["speech_started"] = True
            elif mtype == "conversation.item.input_audio_transcription.text":
                seen["transcription_text"] = True
            elif mtype == "input_audio_buffer.committed":
                seen["audio_committed"] = True
            elif mtype == "conversation.item.input_audio_transcription.completed":
                seen["transcript"] = msg.get("transcript")
                break
            elif mtype == "conversation.item.input_audio_transcription.failed":
                raise AssertionError(f"识别失败: {msg.get('message')}")
            elif mtype == "error":
                raise AssertionError(f"服务端返回 error: {msg.get('error')}")

        assert seen["speech_started"], "未收到 speech_started（VAD 未触发断句）"
        assert seen["transcript"], "未收到 transcription.completed 或 transcript 为空"

        # 5) session.finish —— 回 session.finished，且连接应保持（Java 跨多次 process() 复用）
        await ws.send(json.dumps({"type": "session.finish"}))
        finished = await _recv_json(ws, timeout=10)
        assert finished.get("type") == "session.finished", f"应回 session.finished, 实际={finished.get('type')}"

        # 连接复用验证：finish 后再送一段音频，应能开启新的一轮（再收到 speech_started）
        await ws.send(json.dumps({"type": "input_audio_buffer.append",
                                   "audio": base64.b64encode(make_pcm(speech_ms=600, silence_ms=600)).decode("ascii")}))
        reused = False
        deadline = time.monotonic() + 12
        while time.monotonic() < deadline:
            msg = await _recv_json(ws, timeout=max(0.5, deadline - time.monotonic()))
            if msg.get("type") == "conversation.item.input_audio_transcription.completed":
                reused = bool(msg.get("transcript"))
                break
        assert reused, "session.finish 后连接应可复用并再次识别（Java 复用同一连接）"

    return seen


# ─────────────────────────── 服务端拉起（mock 后端） ───────────────────────────


def _free_port() -> int:
    with contextlib.closing(socket.socket(socket.AF_INET, socket.SOCK_STREAM)) as sock:
        sock.bind(("127.0.0.1", 0))
        return sock.getsockname()[1]


def start_mock_server() -> tuple:
    """在本进程后台线程拉起适配层：mock 后端 + energy VAD（零第三方依赖，纯 CPU）。

    返回 ``(url, server, thread)``；调用方负责置 ``server.should_exit=True`` 收尾。
    """
    port = _free_port()
    # 关键：在 import/加载配置前用环境变量锁定 mock 后端与 energy VAD，避免依赖 GPU / webrtc / silero
    os.environ["ASRWS_BACKEND__PROVIDER"] = "mock"
    os.environ["ASRWS_VAD__PROVIDER"] = "energy"
    os.environ["ASRWS_VAD__PARTIAL_ENABLED"] = "false"  # 关闭中间预览，令时序更确定
    os.environ["ASRWS_SERVER__PORT"] = str(port)
    os.environ["ASRWS_SERVER__LOG_LEVEL"] = "WARNING"

    import uvicorn
    from app.server import build_app

    config = uvicorn.Config(build_app(None), host="127.0.0.1", port=port,
                            log_level="warning", access_log=False)
    server = uvicorn.Server(config)
    thread = threading.Thread(target=server.run, daemon=True, name="asr-smoke-server")
    thread.start()

    # 等待端口就绪
    for _ in range(100):
        if server.started:
            break
        time.sleep(0.1)
    else:
        raise RuntimeError("mock 服务端启动超时")
    url = f"ws://127.0.0.1:{port}/api-ws/v1/realtime?model=qwen3-asr-flash-realtime"
    return url, server, thread


def main() -> int:
    external = os.environ.get("ASR_SMOKE_URL")
    server = thread = None
    try:
        if external:
            url = external
            print(f"[smoke] 连接已运行的适配层: {url}")
        else:
            url, server, thread = start_mock_server()
            print(f"[smoke] 已拉起 mock 适配层: {url}")

        seen = asyncio.run(run_case(url))
        print("[smoke] ✅ 全部通过：")
        print(f"        speech_started      = {seen['speech_started']}")
        print(f"        audio_committed     = {seen['audio_committed']}")
        print(f"        transcription_text  = {seen['transcription_text']} (中间预览，可能为 False)")
        print(f"        transcript          = {seen['transcript']!r}")
        print("        session.finished + 连接复用 = OK")
        return 0
    except AssertionError as exc:
        print(f"[smoke] ❌ 断言失败: {exc}")
        return 1
    except Exception as exc:  # noqa: BLE001
        import traceback
        print(f"[smoke] ❌ 异常: {exc}")
        traceback.print_exc()
        return 2
    finally:
        if server is not None:
            server.should_exit = True
        if thread is not None:
            thread.join(timeout=5)


if __name__ == "__main__":
    sys.exit(main())
