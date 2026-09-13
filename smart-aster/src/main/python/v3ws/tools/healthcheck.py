"""容器存活探针：GET 本进程 HTTP 根路径，200 即认为存活。

为什么不用 ``/healthz``::

    /healthz 会连带探测推理后端，内网 Omni 推理服务尚未就绪或短暂抖动时返回 503。
    把它当 Docker/K8s 的**存活**探针，会让编排系统在推理侧抖动时反复重启
    本来健康的适配层进程，反而放大故障。

    因此这里只判「本进程能否接受连接并应答」；后端可用性属于**就绪**语义，
    请在编排层单独探 ``/healthz``（K8s readinessProbe，或部署脚本 / 负载均衡里的就绪检查）。

退出码::

    0 = 存活；1 = 探测失败（进程未监听或已挂）
"""

from __future__ import annotations

import os
import sys
import urllib.error
import urllib.request

# 允许编排层直接指定探测地址，免去读配置（配置损坏时探针仍应能工作）
_URL = os.environ.get("V3WS_HEALTHCHECK_URL", "")
_TIMEOUT = float(os.environ.get("V3WS_HEALTHCHECK_TIMEOUT", "4"))


def _resolve_url() -> str:
    if _URL:
        return _URL
    root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    if root not in sys.path:
        sys.path.insert(0, root)
    try:
        from app.config import load_config

        cfg = load_config()
        host = (cfg.server.host or "0.0.0.0").strip()
        # 0.0.0.0 / :: 是监听通配地址，不能作为探测目标
        if host in ("0.0.0.0", "::", ""):
            host = "127.0.0.1"
        return "http://%s:%d/" % (host, int(cfg.server.port))
    except Exception as exc:  # noqa: BLE001 - 探针自身故障也要给出明确退出码
        print("[healthcheck] 解析监听地址失败: %s: %s" % (type(exc).__name__, exc))
        return "http://127.0.0.1:%s/" % os.environ.get("V3WS_SERVER__PORT", "8090")


def main() -> int:
    url = _resolve_url()
    try:
        with urllib.request.urlopen(url, timeout=_TIMEOUT) as response:  # noqa: S310 - 固定内网地址
            status = getattr(response, "status", None) or response.getcode()
        if status == 200:
            return 0
        print("[healthcheck] %s 返回 %s" % (url, status))
        return 1
    except (urllib.error.URLError, OSError, ValueError) as exc:
        print("[healthcheck] %s 不可达: %s: %s" % (url, type(exc).__name__, exc))
        return 1


if __name__ == "__main__":
    sys.exit(main())
