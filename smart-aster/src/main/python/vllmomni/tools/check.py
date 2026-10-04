"""开发期辅助脚本：语法编译检查 + 结构自检（不参与运行时部署）。

用法::

    python tools/check.py            # 编译全部 .py 并打印模块结构摘要
    python tools/check.py --strict   # 额外要求关键符号存在，缺失即以非零码退出

除 ``app/`` 外还会编译 ``tools/`` 与 ``tests/``，并校验 ``config/adapter.yaml`` 能真正
加载为 ``AdapterConfig``：配置写错应该在这里就暴露，而不是等到第一通电话打进来。
"""

from __future__ import annotations

import compileall
import os
import sys
import traceback

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
APP = os.path.join(ROOT, "app")
# 一并编译的目录：交付物里的脚本写坏了也得在自检阶段报出来
SOURCE_DIRS = [APP, os.path.join(ROOT, "tools"), os.path.join(ROOT, "tests")]

# 关键符号：确保交付物完整，缺任一即视为未就绪
REQUIRED = [
    ("app.config", ["AdapterConfig", "load_config", "to_dict"]),
    ("app.audio", ["b64_decode", "b64_encode", "resample", "wav_wrap", "iter_chunks", "bytes_to_ms"]),
    ("app.protocol.events", ["session_created", "session_updated", "response_created", "response_done",
                             "audio_delta", "benign_cancel_error", "function_call_args_done"]),
    ("app.protocol.session_model", ["SessionState", "TurnDetection", "realtime_tools_to_chat"]),
    ("app.vad.detector", ["TurnDetector", "create_detector", "create_shared_detector"]),
    ("app.backend.base", ["OmniBackend", "TurnRequest", "TurnChunk", "create_backend", "audio_content_part"]),
    ("app.backend.openai_http", ["OpenAiHttpBackend"]),
    ("app.backend.mock", ["MockBackend"]),
    ("app.asr.transcriber", ["Transcriber", "create_transcriber"]),
    ("app.session.history", ["ConversationHistory", "ToolCallRecord"]),
    ("app.session.response_runner", ["ResponseRunner", "ResponseOutcome"]),
    ("app.session.omni_session", ["OmniSession"]),
    ("app.server", ["create_app", "SessionManager"]),
]


def compile_sources() -> bool:
    ok = True
    for source_dir in SOURCE_DIRS:
        if not os.path.isdir(source_dir):
            continue
        ok = bool(compileall.compile_dir(source_dir, quiet=1, force=True, legacy=False)) and ok
    print("[check] 语法编译: %s" % ("通过" if ok else "失败"))
    return ok


def check_config() -> bool:
    """校验 adapter.yaml 可加载，且采样率与 Java 侧硬编码一致"""
    sys.path.insert(0, ROOT)
    try:
        from app.config import AdapterConfig, load_config

        cfg = load_config(os.path.join(ROOT, "config", "adapter.yaml"))
    except Exception:  # noqa: BLE001
        print("[check] config/adapter.yaml 加载失败")
        traceback.print_exc()
        return False
    ok = isinstance(cfg, AdapterConfig)
    # BailianRealtimeOmniV3Adapter 里 INPUT_RATE/OUTPUT_RATE 是常量，改了就全链路错位
    for label, actual, expect in (("input_sample_rate", cfg.model.input_sample_rate, 16000),
                                  ("output_sample_rate", cfg.model.output_sample_rate, 24000)):
        if actual != expect:
            print("[check] model.%s=%s, 必须为 %d（Java 侧硬编码）" % (label, actual, expect))
            ok = False
    if not cfg.model.default_model:
        print("[check] model.default_model 为空, 适配层无法确定请求上游用哪个模型")
        ok = False
    print("[check] 配置加载: %s" % ("通过" if ok else "失败"))
    return ok


def import_check(strict: bool) -> bool:
    sys.path.insert(0, ROOT)
    ok = True
    for module_name, symbols in REQUIRED:
        try:
            module = __import__(module_name, fromlist=["*"])
        except Exception:  # noqa: BLE001
            print("[check] 导入失败: %s" % module_name)
            traceback.print_exc()
            ok = False
            continue
        missing = [s for s in symbols if not hasattr(module, s)]
        if missing:
            print("[check] %s 缺少符号: %s" % (module_name, missing))
            ok = False
        else:
            print("[check] %s 符号齐备(%d)" % (module_name, len(symbols)))
    if not ok and strict:
        return False
    return ok


def main() -> int:
    strict = "--strict" in sys.argv
    results = [compile_sources(), import_check(strict), check_config()]
    if all(results):
        print("[check] 全部检查通过")
        return 0
    print("[check] 存在未通过项")
    return 1


if __name__ == "__main__":
    sys.exit(main())
