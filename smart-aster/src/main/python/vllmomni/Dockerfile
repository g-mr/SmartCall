# =============================================================================
# Qwen3-Omni WebSocket 适配层 —— 运行镜像（纯 CPU 协议中间件）
# -----------------------------------------------------------------------------
# 本镜像只含 WebSocket 协议适配层，不含任何模型或推理框架（torch / vllm 等）。
# 模型侧（Qwen3-Omni）已在内网通过 OpenAI 兼容 HTTP 端点提供服务，运行时用
# V3WS_BACKEND__BASE_URL 指向它即可；用户语音转写复用同一模型（asr.provider=omni），
# 因此镜像内无需任何外部 ASR 模型或依赖。
#
# 构建（在本目录 v3ws/ 下执行）：
#   docker build -t smartcall/v3ws-adapter:1.0.0 .
#
# 按需选装 VAD 实现（不传默认 webrtc；运行时缺包会自动回退能量门限）：
#   docker build --build-arg V3WS_VAD=silero -t smartcall/v3ws-adapter:1.0.0 .
#   docker build --build-arg V3WS_VAD=none   -t smartcall/v3ws-adapter:1.0.0 .
#
# 内网离线构建：把 wheels/ 放进构建上下文后
#   docker build --build-arg PIP_ARGS="--no-index --find-links /wheels" -t ... .
#
# 运行（生产统一用 docker compose，关键参数集中在同目录 .env）：
#   cp .env.example .env && vi .env     # 填 BACKEND_URL / SERVED_MODEL 等（连云端点再填 BACKEND_API_KEY）
#   docker compose up -d                # 或 ./scripts/run-image.sh（可顺带 docker load 导入镜像 tar）
#   docker compose ps && docker compose logs -f adapter
#
# 构建 + 导出 tar + 迁移内网 + 导入运行：见 scripts/build-image.sh 与 scripts/run-image.sh。
# ⚠ 纯 CPU 适配层，选 webrtc 时体积约 200MB；选 silero 因含 torch 会显著增大。
# =============================================================================

# 基础镜像可换成内网私服镜像（如 harbor.example.com/library/python:3.11-slim）
ARG BASE_IMAGE=python:3.11-slim
FROM ${BASE_IMAGE}

# ---- 构建期可调项 ----
# pip 源：内网请指向私服（如 https://mirrors.example.com/pypi/simple）
ARG PIP_INDEX_URL=https://pypi.org/simple
# 额外 pip 参数，例如离线安装： --no-index --find-links /wheels
ARG PIP_ARGS=""
# VAD 实现：none(仅能量兜底) | webrtc(数十KB，内网CPU推荐) | silero(精度最佳，含torch约1GB)
ARG V3WS_VAD=webrtc
# 高质量重采样：后端采样率与协议 24kHz 不一致时才需要
ARG V3WS_SOXR=true

ENV PYTHONUNBUFFERED=1 \
    PYTHONDONTWRITEBYTECODE=1 \
    PIP_NO_CACHE_DIR=1 \
    PIP_DISABLE_PIP_VERSION_CHECK=1 \
    # 中文日志/转写在容器内不得因 ASCII 编码报错
    LANG=C.UTF-8 \
    LC_ALL=C.UTF-8

WORKDIR /app

# ---- 依赖安装：单独一层，代码变更不会击穿缓存 ----
# requirements.txt 首行是 PEP 263 编码声明，删掉会导致中文环境下 pip 解码失败
COPY requirements.txt ./
RUN set -eux; \
    pip install --index-url "${PIP_INDEX_URL}" ${PIP_ARGS} -r requirements.txt; \
    if [ "${V3WS_SOXR}" = "true" ]; then \
        pip install --index-url "${PIP_INDEX_URL}" ${PIP_ARGS} "soxr>=0.3"; \
    fi; \
    case "${V3WS_VAD}" in \
        webrtc) pip install --index-url "${PIP_INDEX_URL}" ${PIP_ARGS} "webrtcvad-wheels>=2.0.11" ;; \
        silero) pip install --index-url "${PIP_INDEX_URL}" ${PIP_ARGS} \
                    "silero-vad>=5.1" "onnxruntime>=1.16" \
                    --extra-index-url https://download.pytorch.org/whl/cpu ;; \
        none|"") echo "[build] 未选装 VAD 依赖，运行时回退能量门限" ;; \
        *) echo "[build] 未知 V3WS_VAD=${V3WS_VAD}" && exit 1 ;; \
    esac

# ---- 代码 ----
COPY app ./app
COPY config ./config
COPY tools ./tools
# 现场验收探针随镜像交付，便于在目标环境直接联调（不增加运行时依赖）
COPY tests ./tests

# 配置文件外置优先：挂载卷后可不改镜像即调整参数。
# ASR 用配置默认值 omni（复用后端），无需在此下发。
# VAD 固定下发 auto：create_detector 对未识别的 provider 会直接抛 RuntimeError（不会静默兜底），
# 而 auto 会按 silero → webrtc → energy 顺序探测，正好命中本镜像构建期实际装上的那一个
ENV V3WS_CONFIG=/app/config/adapter.yaml \
    V3WS_VAD__PROVIDER=auto

# 非 root 运行：适配层只监听端口与读配置，无需任何特权。
# HOME 即 /app 且已 chown，任何库需要写 ~/.cache 时也有可写目录
RUN groupadd --system --gid 10001 v3ws \
    && useradd --system --uid 10001 --gid v3ws --home-dir /app --shell /usr/sbin/nologin v3ws \
    && chown -R v3ws:v3ws /app
USER v3ws

EXPOSE 8090

# 存活探针只判本进程能否应答（HTTP 200），不连带探测模型侧：
# /healthz 会在推理后端不可用时返回 503，若拿它做存活探针，后端抖动会引发无谓重启
HEALTHCHECK --interval=30s --timeout=5s --start-period=15s --retries=3 \
    CMD ["python", "tools/healthcheck.py"]

ENTRYPOINT ["python", "-m", "app"]
CMD ["--config", "/app/config/adapter.yaml"]
