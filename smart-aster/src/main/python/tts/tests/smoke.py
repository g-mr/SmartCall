"""TTS 适配层协议联调冒烟测试（mock 后端，无需 GPU / 无需真实模型）。

用途：在**不接内网 Qwen3-TTS** 的情况下，验证适配层对 Java 侧 ``DashScopeQwenTtsClient``
（百炼 Qwen-TTS Realtime 语音合成协议）的时序与字段兼容性——这也是 Dockerfile ``COPY tests``
纳入镜像、供 CI 在容器内自检的脚本。

覆盖的关键契约（逐条对齐 ``QwenTtsRealtimeCallback.onEvent``）：
  1. 握手后立即下发 ``session.created`` 且携带 ``session.id``（缺失会导致 Java SDK NPE）；
  2. ``session.update`` 回 ``session.updated``，且采样率/音色被正确合并；
  3. ``input_text_buffer.append`` + ``commit`` 触发合成，逐帧下发 ``response.audio.delta``——
     **音频字段名必须是 ``delta``**（Java 侧硬编码 ``getString(message,"delta")`` → Base64 解码
     → 写 OutputStream），值为裸 PCM16（偶数字节）；
  4. 合成结束回 ``response.done``（**有且仅有一次**，Java 用它 countDown ``completionLatch``）；
  5. ``session.finish`` 回 ``session.finished``，且**连接保持**（验证 Java 跨多次 process() 复用）。

运行：
    # 方式一：脚本自拉起 mock 后端服务（默认，端口自动分配）
    python tests/smoke.py

    # 方式二：连已运行的适配层（如 docker compose 起的真机 / mock 实例）
    TTS_SMOKE_URL="ws://127.0.0.1:8092/api-ws/v1/realtime?model=test" python tests/smoke.py

退出码 0=全部通过，非 0=失败（CI 可据此判定）。
"""

from __future__ import annotations

import asyncio
import base64
import contextlib
import json
import os
import socket
import sys
import threading
import time

# 让 `python tests/smoke.py` 直跑时也能解析 app.* 绝对导入（把包根 tts/ 加入 sys.path）
_PKG_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
if _PKG_ROOT not in sys.path:
    sys.path.insert(0, _PKG_ROOT)

# 与 Java 侧 DashScopeProperty.TtsOption.sampleRate 一致（电话 VoIP 默认 8000）
OUTPUT_SAMPLE_RATE = 8000
SAMPLE_WIDTH = 2  # 16bit
TEST_TEXT = "你好，这是内网 Qwen3-TTS 适配层的联调合成语音。"


# ─────────────────────────── 客户端协议流程 ───────────────────────────


async def _recv_json(ws, timeout: float):
    raw = await asyncio.wait_for(ws.recv(), timeout=timeout)
    return json.loads(raw)


async def _synthesize_once(ws, text: str, timeout: float = 15.0) -> dict:
    """发送一段文本并收集一次完整合成响应，返回 {deltas, audio_bytes, audio_ms, done}。

    严格校验 ``response.audio.delta`` 的 ``delta`` 字段（Java 硬编码读取路径）与
    ``response.done`` 的唯一性；遇到 ``error`` 事件立即失败。
    """
    await ws.send(json.dumps({"type": "input_text_buffer.append", "text": text}))
    await ws.send(json.dumps({"type": "input_text_buffer.commit"}))

    result = {"committed": False, "deltas": 0, "audio_bytes": 0, "done": 0,
              "response_created": False, "audio_done": False}
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        msg = await _recv_json(ws, timeout=max(0.5, deadline - time.monotonic()))
        mtype = msg.get("type")
        if mtype == "input_text_buffer.committed":
            result["committed"] = True
        elif mtype == "response.created":
            result["response_created"] = True
        elif mtype == "response.audio.delta":
            # ⚠ 关键契约：音频必须放在 `delta` 字段，Java 侧 getString(message,"delta") 硬编码读取
            assert "delta" in msg, "response.audio.delta 缺少 delta 字段（Java 侧将取不到音频）"
            assert not msg.get("audio") and not msg.get("data"), \
                "音频应放 delta 字段，而非 audio/data（与 Java 读取路径不符）"
            pcm = base64.b64decode(msg["delta"])
            assert len(pcm) > 0, "response.audio.delta 的 delta 解码后为空"
            assert len(pcm) % SAMPLE_WIDTH == 0, "PCM16 音频字节数应为偶数"
            result["deltas"] += 1
            result["audio_bytes"] += len(pcm)
        elif mtype == "response.audio.done":
            result["audio_done"] = True
        elif mtype == "response.done":
            result["done"] += 1
            break
        elif mtype == "error":
            raise AssertionError(f"服务端返回 error: {msg.get('error')}")
    result["audio_ms"] = int(result["audio_bytes"] / SAMPLE_WIDTH * 1000.0 / OUTPUT_SAMPLE_RATE)
    return result


async def run_case(url: str) -> dict:
    """跑一遍完整合成流程（断言失败抛 AssertionError）"""
    import websockets  # uvicorn[standard] 附带

    # max_size=None：放开客户端接收帧上限，避免大音频帧/大 session 体被截断
    async with websockets.connect(url, max_size=None) as ws:
        # 1) session.created —— 必须携带 session.id，否则 Java SDK onMessage 取 id 会 NPE
        created = await _recv_json(ws, timeout=10)
        assert created.get("type") == "session.created", f"首帧应为 session.created, 实际={created.get('type')}"
        session = created.get("session") or {}
        assert session.get("id"), "session.created 缺少 session.id（Java SDK 会 NPE）"

        # 2) session.update —— 下发电话场景参数（8000Hz / pcm / 音色 / 语速 / 音量），对齐 buildSessionConfig
        await ws.send(json.dumps({
            "type": "session.update",
            "session": {
                "voice": "Cherry",           # 百炼音色名，经 voice_map 映射（此处未配映射则原样透传）
                "mode": "commit",
                "sample_rate": OUTPUT_SAMPLE_RATE,
                "format": "pcm",
                "speech_rate": 1.0,
                "volume": 50,
            },
        }))
        updated = await _recv_json(ws, timeout=10)
        assert updated.get("type") == "session.updated", f"应回 session.updated, 实际={updated.get('type')}"
        up_session = updated.get("session") or {}
        assert up_session.get("sample_rate") == OUTPUT_SAMPLE_RATE, \
            f"session.update 未合并输出采样率, 实际={up_session.get('sample_rate')}"

        # 3)+4) append + commit → 收集 response.audio.delta* 与 response.done
        first = await _synthesize_once(ws, TEST_TEXT)
        assert first["committed"], "未收到 input_text_buffer.committed"
        assert first["response_created"], "未收到 response.created"
        assert first["deltas"] > 0, "未收到任何 response.audio.delta（音频未下发）"
        assert first["audio_bytes"] > 0, "音频总字节为 0"
        assert first["audio_ms"] > 300, f"合成音频过短({first['audio_ms']}ms)，疑似重采样/切片异常"
        assert first["done"] == 1, f"response.done 应有且仅有一次, 实际={first['done']}"

        # 5) session.finish —— 回 session.finished，且连接应保持（Java 跨多次 process() 复用）
        await ws.send(json.dumps({"type": "session.finish"}))
        finished = await _recv_json(ws, timeout=10)
        assert finished.get("type") == "session.finished", f"应回 session.finished, 实际={finished.get('type')}"

        # 6) 连接复用验证：finish 后再送一段文本，应能完成第二次合成（Java 复用同一连接）
        second = await _synthesize_once(ws, "第二句复用连接的合成测试。")
        assert second["done"] == 1 and second["deltas"] > 0, \
            "session.finish 后连接应可复用并再次合成（Java 复用同一连接）"

    return {"first": first, "second": second}


# ─────────────────────────── 服务端拉起（mock 后端） ───────────────────────────


def _free_port() -> int:
    with contextlib.closing(socket.socket(socket.AF_INET, socket.SOCK_STREAM)) as sock:
        sock.bind(("127.0.0.1", 0))
        return sock.getsockname()[1]


def start_mock_server() -> tuple:
    """在本进程后台线程拉起适配层：mock 后端（零第三方模型依赖，纯 CPU）。

    返回 ``(url, server, thread)``；调用方负责置 ``server.should_exit=True`` 收尾。
    """
    port = _free_port()
    # 关键：在 import/加载配置前用环境变量锁定 mock 后端，避免依赖 GPU / 真实模型
    os.environ["TTSWS_BACKEND__PROVIDER"] = "mock"
    os.environ["TTSWS_MODEL__OUTPUT_SAMPLE_RATE"] = str(OUTPUT_SAMPLE_RATE)
    os.environ["TTSWS_TTS__PACE_REALTIME"] = "false"  # 尽快下发，测试不等待真实播放节奏
    os.environ["TTSWS_SERVER__PORT"] = str(port)
    os.environ["TTSWS_SERVER__LOG_LEVEL"] = "WARNING"

    import uvicorn
    from app.server import build_app

    config = uvicorn.Config(build_app(None), host="127.0.0.1", port=port,
                            log_level="warning", access_log=False)
    server = uvicorn.Server(config)
    thread = threading.Thread(target=server.run, daemon=True, name="tts-smoke-server")
    thread.start()

    # 等待端口就绪
    for _ in range(100):
        if server.started:
            break
        time.sleep(0.1)
    else:
        raise RuntimeError("mock 服务端启动超时")
    url = f"ws://127.0.0.1:{port}/api-ws/v1/realtime?model=qwen3-tts-flash-realtime"
    return url, server, thread


def main() -> int:
    external = os.environ.get("TTS_SMOKE_URL")
    server = thread = None
    try:
        if external:
            url = external
            print(f"[smoke] 连接已运行的适配层: {url}")
        else:
            url, server, thread = start_mock_server()
            print(f"[smoke] 已拉起 mock 适配层: {url}")

        seen = asyncio.run(run_case(url))
        first, second = seen["first"], seen["second"]
        print("[smoke] ✅ 全部通过：")
        print(f"        session.created / session.updated = OK (输出采样率={OUTPUT_SAMPLE_RATE})")
        print(f"        input_text_buffer.committed       = {first['committed']}")
        print(f"        response.audio.delta 帧数         = {first['deltas']} (字段名=delta, 裸PCM16)")
        print(f"        合成音频                           = {first['audio_ms']}ms / {first['audio_bytes']}字节")
        print(f"        response.done(有且仅一次)          = {first['done']}")
        print(f"        session.finished + 连接复用        = OK (第二次合成 {second['deltas']} 帧/{second['audio_ms']}ms)")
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
