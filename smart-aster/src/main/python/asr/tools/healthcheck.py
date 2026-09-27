"""存活探针：只判本进程能否应答（HTTP 200），不连带探测模型侧。

/healthz 会在 Qwen3-ASR 后端不可用时返回 503，若拿它做存活探针，后端抖动会引发无谓重启。
故这里只请求根路径 ``/``（始终 200），进程存活即视为健康。
"""

from __future__ import annotations

import os
import sys
import urllib.request

def main() -> int:
    host = os.environ.get("ASRWS_SERVER__HOST", "0.0.0.0")
    port = os.environ.get("ASRWS_SERVER__PORT", "8091")
    # 0.0.0.0 是监听通配地址，探活须连本机回环
    target = "127.0.0.1" if host in ("0.0.0.0", "::", "") else host
    url = f"http://{target}:{port}/"
    try:
        with urllib.request.urlopen(url, timeout=5) as resp:
            return 0 if resp.status == 200 else 1
    except Exception:  # noqa: BLE001 - 任何异常都视为不健康
        return 1


if __name__ == "__main__":
    sys.exit(main())
