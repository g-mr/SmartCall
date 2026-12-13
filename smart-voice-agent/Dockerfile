# Agent 运行镜像。
#
# 构建上下文 = 本目录（smart-voice/smart-voice-agent/，与 Dockerfile、pyproject.toml、uv.lock、apps/ 同级）：
#     docker build -t smartcall-agent:latest .
# 若用 docker-compose：context: .   dockerfile: Dockerfile
#
# 关键点（针对中国大陆防火墙）：
#   * apt 走华为云 HTTPS、pip/uv 走清华源，避免拉不下来；
#   * 依赖用 uv 严格按 uv.lock 安装（--frozen），与本地开发环境完全一致、可复现；
#   * Silero VAD 随 LiveKit 插件安装。构建阶段从 hf-mirror 预下载多语言 turn-detector 模型；
#   * onnxruntime（VAD / turn-detector 推理）依赖 libgomp1，需装系统库。
# syntax=docker/dockerfile:1.6
FROM python:3.11-slim

ENV PYTHONUNBUFFERED=1 \
    PYTHONDONTWRITEBYTECODE=1 \
    PYTHONPATH=/app_root \
    PATH="/app_root/.venv/bin:$PATH" \
    HF_ENDPOINT=https://hf-mirror.com \
    HF_HOME=/models/hf \
    HF_HUB_DISABLE_XET=1 \
    HF_HUB_ENABLE_HF_TRANSFER=0

# 系统依赖：libgomp1（onnxruntime 运行时）、ca-certificates（TLS 到云端网关）。
# apt 源切换到华为云 HTTPS（trixie 的 debian / debian-security 都能命中）。
# 不用阿里云：容器内 DNS 曾解析到不可达的 CDN 节点致主索引拉取超时，且 plain HTTP 80 端口易受干扰。
RUN set -eux; \
    if [ -f /etc/apt/sources.list.d/debian.sources ]; then \
        sed -i 's|http://deb.debian.org|https://mirrors.huaweicloud.com|g' /etc/apt/sources.list.d/debian.sources; \
    fi; \
    if [ -f /etc/apt/sources.list ]; then \
        sed -i 's|http://deb.debian.org|https://mirrors.huaweicloud.com|g' /etc/apt/sources.list; \
    fi; \
    apt-get update; \
    apt-get install -y --no-install-recommends libgomp1 ca-certificates; \
    rm -rf /var/lib/apt/lists/*

WORKDIR /app_root

# 先装依赖（利用 Docker 层缓存：pyproject.toml / uv.lock 不变就不重装）。
# pip 从清华源装 uv，再用 uv 按 uv.lock 精确安装到 /app_root/.venv（--frozen 不重新解析）。
COPY pyproject.toml uv.lock ./
RUN --mount=type=cache,target=/root/.cache/uv \
    pip install --no-cache-dir uv -i https://pypi.tuna.tsinghua.edu.cn/simple && \
    uv sync --frozen --no-dev

# 业务代码（agent worker 和 AudioSocket 媒体服务）。
COPY apps /app_root/apps
# 防旁人打断：VoxLock 目标说话人提取模型（enroll/chunk_int8）
COPY models/voxlock /app_root/models/voxlock

# 从 hf-mirror 预下载多语言 turn-detector 模型。
# 这样容器首启无需联网 HuggingFace，冷启动也更快。
# BuildKit 缓存挂载 HF 目录：命中即秒过，不再随 apps 代码改动重复联网下载；再 cp 进镜像层保持自包含（首次构建仍会真下载一次）。
RUN --mount=type=cache,target=/hf-cache \
    HF_HOME=/hf-cache python -m apps.agent download-files && \
    mkdir -p /models/hf && cp -a /hf-cache/. /models/hf/

# 默认启动 agent worker（生产模式）。
CMD ["python", "-m", "apps.agent", "start"]
