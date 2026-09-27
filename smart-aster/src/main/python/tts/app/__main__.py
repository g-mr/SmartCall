"""进程入口。

两种等价启动方式::

    python -m app --config config/tts.yaml
    python app/__main__.py --config config/tts.yaml

生产环境也可直接交给 uvicorn（此时 ``--config`` 通过 ``TTSWS_CONFIG`` 环境变量传入）::

    uvicorn app.server:build_app --factory --host 0.0.0.0 --port 8092 --ws-max-size 4194304
"""

from __future__ import annotations

import argparse
import json
import logging
import os
import sys
from typing import List, Optional

log = logging.getLogger("tts.main")

# 包根目录（tts/）：保证 `python app/__main__.py` 直跑时也能解析 app.* 绝对导入
_PKG_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))


def _parse_args(argv: Optional[List[str]]) -> argparse.Namespace:
    parser = argparse.ArgumentParser(
        prog="tts-ws",
        description="Qwen3-TTS WebSocket 适配层（百炼 Qwen-TTS Realtime 语音合成协议兼容服务端）",
    )
    parser.add_argument("-c", "--config", default=None, help="配置文件路径, 默认查找 config/tts.yaml")
    parser.add_argument("--host", default=None, help="监听地址, 覆盖 server.host")
    parser.add_argument("--port", type=int, default=None, help="监听端口, 覆盖 server.port")
    parser.add_argument("--log-level", default=None, help="日志级别, 覆盖 server.log_level")
    parser.add_argument("--workers", type=int, default=1,
                        help="uvicorn 工作进程数, >1 时以导入串方式启动, 配置须经 TTSWS_CONFIG 传入")
    parser.add_argument("--print-config", action="store_true", help="打印生效配置(密钥脱敏)后退出")
    return parser.parse_args(argv)


def main(argv: Optional[List[str]] = None) -> int:
    args = _parse_args(argv)
    if _PKG_ROOT not in sys.path:
        sys.path.insert(0, _PKG_ROOT)

    from app.config import load_config, to_dict
    from app.server import create_app, setup_logging

    if args.config:
        os.environ["TTSWS_CONFIG"] = os.path.abspath(args.config)
    cfg = load_config(args.config)
    if args.host:
        cfg.server.host = args.host
    if args.port:
        cfg.server.port = args.port
    if args.log_level:
        cfg.server.log_level = args.log_level
    setup_logging(cfg.server.log_level)

    if args.print_config:
        print(json.dumps(to_dict(cfg), ensure_ascii=False, indent=2))
        return 0

    import uvicorn

    workers = max(1, args.workers)
    ws_max_size = max(cfg.server.max_message_bytes, 1024 * 1024)
    kwargs = {
        "host": cfg.server.host,
        "port": cfg.server.port,
        "log_config": None,
        "access_log": False,
        "ws_max_size": ws_max_size,
        "timeout_graceful_shutdown": 10,
    }
    if workers > 1:
        if args.host or args.port or args.log_level:
            log.warning("[tts] workers>1 时命令行覆盖项不生效, 请改用 TTSWS_* 环境变量或配置文件")
        if args.config:
            os.environ["TTSWS_CONFIG"] = os.path.abspath(args.config)
        log.info("[tts] 以 %d 个工作进程启动", workers)
        uvicorn.run("app.server:build_app", factory=True, workers=workers, **kwargs)
        return 0

    log.info("[tts] 监听 ws://%s:%d%s, 合成后端=%s, ws_max_size=%d",
             cfg.server.host, cfg.server.port, cfg.server.path, cfg.backend.provider, ws_max_size)
    uvicorn.run(create_app(cfg), **kwargs)
    return 0


if __name__ == "__main__":
    sys.exit(main())
