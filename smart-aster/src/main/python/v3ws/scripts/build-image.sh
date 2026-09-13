#!/usr/bin/env bash
# =============================================================================
# 构建适配层 Docker 镜像，并（可选）导出为 tar 用于迁移到内网
# -----------------------------------------------------------------------------
# 在**能访问 pip 源**的构建机上执行（公网或内网私服均可）。产出的镜像是纯 CPU 协议
# 适配层，不含任何模型/推理框架；模型侧只需在内网另行提供 OpenAI 兼容 HTTP 端点。
#
# 用法：
#   ./scripts/build-image.sh                       # 仅构建 smartcall/v3ws-adapter:<TAG>
#   ./scripts/build-image.sh --save                # 构建后导出 dist/v3ws-adapter-<TAG>.tar
#   ./scripts/build-image.sh --vad silero --save    # 选装 Silero VAD 再导出
#   TAG=1.2.0 PIP_INDEX_URL=https://mirrors.corp/pypi/simple ./scripts/build-image.sh --save
#
# 完全离线构建：先在别处 pip download 好 wheels/ 放进本目录，再
#   PIP_ARGS="--no-index --find-links /wheels" ./scripts/build-image.sh --save
#
# 环境变量：IMAGE / TAG / V3WS_VAD / V3WS_SOXR / PIP_INDEX_URL / PIP_ARGS / DIST_DIR
# =============================================================================
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

IMAGE="${IMAGE:-smartcall/v3ws-adapter}"
TAG="${TAG:-1.0.0}"
VAD="${V3WS_VAD:-webrtc}"
SOXR="${V3WS_SOXR:-true}"
PIP_INDEX_URL="${PIP_INDEX_URL:-https://pypi.org/simple}"
PIP_ARGS="${PIP_ARGS:-}"
DIST_DIR="${DIST_DIR:-$ROOT/dist}"
SAVE=0

while [[ $# -gt 0 ]]; do
    case "$1" in
        --save) SAVE=1; shift ;;
        --vad)  VAD="${2:-}"; shift 2 ;;
        --tag)  TAG="${2:-}"; shift 2 ;;
        *) echo "[build] 未知参数: $1" >&2; exit 2 ;;
    esac
done

FULL="${IMAGE}:${TAG}"
echo "[build] 构建镜像 ${FULL} (VAD=${VAD}, SOXR=${SOXR}, pip=${PIP_INDEX_URL})"

# 用数组承载 build-arg，避免 PIP_ARGS 为空时拼进一个空参数
build_args=(
    --build-arg "V3WS_VAD=${VAD}"
    --build-arg "V3WS_SOXR=${SOXR}"
    --build-arg "PIP_INDEX_URL=${PIP_INDEX_URL}"
)
if [[ -n "$PIP_ARGS" ]]; then
    build_args+=(--build-arg "PIP_ARGS=${PIP_ARGS}")
fi

docker build "${build_args[@]}" -t "$FULL" .

if [[ "$SAVE" != "1" ]]; then
    echo "[build] 完成: ${FULL}（加 --save 可导出 tar 迁移内网）"
    exit 0
fi

mkdir -p "$DIST_DIR"
out="${DIST_DIR}/v3ws-adapter-${TAG}.tar"
echo "[build] 导出镜像到 ${out} ..."
docker save -o "$out" "$FULL"
size="$(du -h "$out" 2>/dev/null | cut -f1)"
echo "[build] 完成: ${out} (${size:-未知大小})"
echo "[build] 下一步：把 ${out} 拷进内网，在内网主机执行 scripts/run-image.sh --load 导入并运行"
