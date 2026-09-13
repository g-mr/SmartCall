#!/usr/bin/env bash
# =============================================================================
# 裸机 / 虚拟机启动脚本（Linux）
# -----------------------------------------------------------------------------
# 用法：
#   ./scripts/start.sh                     # 首次会自动建 venv 并装依赖，然后前台启动
#   ./scripts/start.sh --mock              # 用 mock 后端启动，无 GPU 也能联调 Java 侧
#   ./scripts/start.sh --port 8090 --workers 2
#   INSTALL_ONLY=1 ./scripts/start.sh      # 只装依赖不启动（内网预热/CI 用）
#
# 常用环境变量（等价于改 config/adapter.yaml，优先级更高）：
#   V3WS_BACKEND__BASE_URL=http://10.0.0.12:8091/v1
#   V3WS_AUTH__API_KEYS='["sk-intranet-xxx"]'
#   V3WS_MODEL__ALIASES='{"qwen3-omni-flash-realtime":"qwen3-omni"}'
# =============================================================================
set -euo pipefail

# 脚本所在目录的上一级即服务根目录（v3ws/）
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

PYTHON_BIN="${PYTHON_BIN:-python3}"
VENV_DIR="${VENV_DIR:-$ROOT/.venv}"
CONFIG="${V3WS_CONFIG:-$ROOT/config/adapter.yaml}"
PIP_INDEX_URL="${PIP_INDEX_URL:-}"

# ---- 参数解析：本脚本只吃掉自己认识的，其余原样透传给 python -m app ----
MODE="run"
EXTRA_ARGS=()
while [[ $# -gt 0 ]]; do
    case "$1" in
        --mock)
            MODE="mock"
            shift
            ;;
        --install-only)
            MODE="install"
            shift
            ;;
        *)
            EXTRA_ARGS+=("$1")
            shift
            ;;
    esac
done

# ---- 1. Python 版本闸门 ----
# 代码兼容 3.8+，但 3.8 已 EOL；低于 3.8 直接拒绝，避免运行期出现难懂的语法错误
if ! "$PYTHON_BIN" -c 'import sys; sys.exit(0 if sys.version_info >= (3, 8) else 1)'; then
    echo "[start] 需要 Python >= 3.8，当前 $("$PYTHON_BIN" -V 2>&1)" >&2
    exit 1
fi
echo "[start] Python: $("$PYTHON_BIN" -V 2>&1) ($PYTHON_BIN)"

# ---- 2. 虚拟环境 ----
if [[ ! -x "$VENV_DIR/bin/python" ]]; then
    echo "[start] 创建虚拟环境: $VENV_DIR"
    "$PYTHON_BIN" -m venv "$VENV_DIR"
fi
# shellcheck disable=SC1091
source "$VENV_DIR/bin/activate"
echo "[start] venv: $VENV_DIR"

# ---- 3. 依赖安装 ----
# requirements.txt 首行是 PEP 263 编码声明，中文环境下缺它会 UnicodeDecodeError
PIP_ARGS=(-r requirements.txt)
[[ -n "$PIP_INDEX_URL" ]] && PIP_ARGS+=(--index-url "$PIP_INDEX_URL")

echo "[start] 安装核心依赖..."
pip install --disable-pip-version-check "${PIP_ARGS[@]}"

# 可选能力按需装：全部为延迟导入，缺包时运行期自动降级
install_optional() {
    local label="$1"
    shift
    echo "[start] 安装 $label ..."
    local index_args=()
    if [[ -n "$PIP_INDEX_URL" ]]; then
        index_args=(--index-url "$PIP_INDEX_URL")
    fi
    # 空数组在 bash 4.3 及以下配合 set -u 展开会报 unbound variable，故加守卫
    pip install --disable-pip-version-check ${index_args[@]+"${index_args[@]}"} "$@"
}

case "${V3WS_VAD:-webrtc}" in
    webrtc) install_optional "WebRTC VAD" "webrtcvad-wheels>=2.0.11" ;;
    silero) install_optional "Silero VAD(含 torch/onnxruntime, 约 1GB)" \
                "silero-vad>=5.1" "onnxruntime>=1.16" \
                --extra-index-url https://download.pytorch.org/whl/cpu ;;
    *)      echo "[start] 未选装 VAD 依赖，运行时回退能量门限（仅建议联调）" ;;
esac

# ASR 无需安装任何依赖：Qwen3-Omni 端对端自带 ASR，asr.provider=omni 直接复用推理后端

# 不用 `A && B` 写法：set -e 下条件为假会让整个语句返回非零而误杀脚本
if [[ "${V3WS_SOXR:-true}" == "true" ]]; then
    install_optional "soxr 重采样" "soxr>=0.3"
fi

if [[ "$MODE" == "install" || "${INSTALL_ONLY:-0}" == "1" ]]; then
    echo "[start] 依赖安装完成（INSTALL_ONLY），未启动服务"
    exit 0
fi

# ---- 4. 启动前自检 ----
# 编译 + 关键符号检查，配置写错时在这里就失败，而不是等到第一通电话打进来
echo "[start] 启动前自检..."
python tools/check.py --strict
# 注意不要接 `| head`：head 提前关闭管道会让 python 收到 SIGPIPE，
# 在 pipefail 下被判定为失败而中断启动
if [[ "${PRINT_CONFIG:-0}" == "1" ]]; then
    python -m app --config "$CONFIG" --print-config
fi

if [[ "$MODE" == "mock" ]]; then
    # mock 后端 + 能量 VAD + 关节流：无 GPU、无额外依赖即可让 Java 侧完整跑通协议
    export V3WS_BACKEND__PROVIDER=mock
    export V3WS_VAD__PROVIDER=energy
    export V3WS_OUTPUT__PACING_ENABLED=false
    echo "[start] 以 mock 后端启动（仅联调，不产生真实语音）"
fi

# ---- 5. 启动 ----
# exec 接管 PID，让 systemd / docker stop 的信号直达 python 进程（优雅关闭会话）；
# 空数组在 bash 4.3 及以下配合 set -u 展开会报错，故用 ${arr[@]+...} 守卫。
# 监听地址由 app.__main__ 自己打日志，此处不再重复拼（避免嵌套引号与多余一次配置加载）
exec python -m app --config "$CONFIG" ${EXTRA_ARGS[@]+"${EXTRA_ARGS[@]}"}
