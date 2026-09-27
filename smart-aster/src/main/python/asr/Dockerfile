# =============================================================================
# Qwen3-ASR WebSocket 适配层 —— 运行镜像（纯 CPU 协议中间件）
# -----------------------------------------------------------------------------
# 本镜像只含 WebSocket 协议适配层，不含任何模型或推理框架（torch / vllm 等）。
# 模型侧（Qwen3-ASR-1.7B）已在内网通过 vLLM 的 OpenAI 兼容 HTTP 端点提供服务，
# 运行时用 ASRWS_BACKEND__BASE_URL 指向它即可。
#
# 构建（在本目录 asr/ 下执行）：
#   docker build -t smartcall/qwen3-asr-ws:1.0.0 .
#
# 按需选装 VAD 实现（不传默认 webrtc；运行时缺包会自动回退能量门限）：
#   docker build --build-arg ASR_VAD=none -t smartcall/qwen3-asr-ws:1.0.0 .
#
# 内网离线构建：把 wheels/ 放进构建上下文后
#   docker build --build-arg PIP_ARGS="--no-index --find-links /wheels" -t ... .
#
# 导出镜像供内网运行（外网构建 → 内网运行的关键一步）：
#   docker save -o qwen3-asr-ws.tar smartcall/qwen3-asr-ws:1.0.0
#   # 拷到内网后：docker load -i qwen3-asr-ws.tar
#   # 或推私有仓库：docker tag smartcall/qwen3-asr-ws:1.0.0 harbor.example.com/smartcall/qwen3-asr-ws:1.0.0 && docker push ...
#
# 运行（docker compose 只编排、不构建；关键参数集中在同目录 .env）：
#   cp .env.example .env && vi .env     # 填 BACKEND_URL / SERVED_MODEL 等
#   docker compose up -d
#   docker compose ps && docker compose logs -f asr
#
# ⚠ 纯 CPU 适配层，选 webrtc 时体积约 200MB。仅在 Linux 服务器运行。
# =============================================================================

# 基础镜像可换成内网私服镜像（如 harbor.example.com/library/python:3.11-slim）
ARG BASE_IMAGE=python:3.11-slim
FROM ${BASE_IMAGE}

# ---- 构建期可调项 ----
# pip 源：内网请指向私服（如 https://mirrors.example.com/pypi/simple）
ARG PIP_INDEX_URL=https://pypi.org/simple
# 额外 pip 参数，例如离线安装： --no-index --find-links /wheels
ARG PIP_ARGS=""
# VAD 实现：none(仅能量兜底) | webrtc(数十KB，内网CPU推荐，原生支持8kHz) | silero(仅16kHz，含torch约1GB)
ARG ASR_VAD=webrtc
# 高质量重采样：8kHz→16kHz 送模型时启用可提升转写精度
ARG ASR_SOXR=true

ENV PYTHONUNBUFFERED=1 \
    PYTHONDONTWRITEBYTECODE=1 \
    PIP_NO_CACHE_DIR=1 \
    PIP_DISABLE_PIP_VERSION_CHECK=1 \
    # 中文日志/转写在容器内不得因 ASCII 编码报错
    LANG=C.UTF-8 \
    LC_ALL=C.UTF-8

WORKDIR /app

# ---- 依赖安装：单独一层，代码变更不会击穿缓存 ----
COPY requirements.txt ./
RUN set -eux; \
    pip install --index-url "${PIP_INDEX_URL}" ${PIP_ARGS} -r requirements.txt; \
    if [ "${ASR_SOXR}" = "true" ]; then \
        pip install --index-url "${PIP_INDEX_URL}" ${PIP_ARGS} "soxr>=0.3"; \
    fi; \
    case "${ASR_VAD}" in \
        webrtc) pip install --index-url "${PIP_INDEX_URL}" ${PIP_ARGS} "webrtcvad-wheels>=2.0.11" ;; \
        silero) pip install --index-url "${PIP_INDEX_URL}" ${PIP_ARGS} \
                    "silero-vad>=5.1" "onnxruntime>=1.16" ;; \
        none|"") echo "[build] 未选装 VAD 依赖，运行时回退能量门限" ;; \
        *) echo "[build] 未知 ASR_VAD=${ASR_VAD}" && exit 1 ;; \
    esac

# ---- 代码 ----
COPY app ./app
COPY config ./config
COPY tools ./tools
COPY tests ./tests

# 配置文件外置优先：挂载卷后可不改镜像即调整参数。
# VAD 固定下发 auto：按 silero → webrtc → energy 顺序探测，命中构建期实际装上的那一个
ENV ASRWS_CONFIG=/app/config/asr.yaml \
    ASRWS_VAD__PROVIDER=auto

# 非 root 运行：适配层只监听端口与读配置，无需任何特权
RUN groupadd --system --gid 10001 asrws \
    && useradd --system --uid 10001 --gid asrws --home-dir /app --shell /usr/sbin/nologin asrws \
    && chown -R asrws:asrws /app
USER asrws

EXPOSE 8091

HEALTHCHECK --interval=30s --timeout=5s --start-period=15s --retries=3 \
    CMD ["python", "tools/healthcheck.py"]

ENTRYPOINT ["python", "-m", "app"]
CMD ["--config", "/app/config/asr.yaml"]
