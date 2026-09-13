#!/usr/bin/env bash
# =============================================================================
# 内网主机部署入口：（可选）导入镜像 tar + 用 docker compose 启动适配层
# -----------------------------------------------------------------------------
# 配置集中在同目录 .env（由 .env.example 复制），本脚本不再逐个传参，只负责：
#   ①（可选）docker load 导入 build-image.sh 产出的镜像 tar
#   ② docker compose up -d 拉起适配层（读 docker-compose.yml + .env）
#
# 用法：
#   cp .env.example .env && vi .env                             # 填 BACKEND_URL / API_KEY / SERVED_MODEL
#   ./scripts/run-image.sh --load dist/v3ws-adapter-1.0.0.tar   # 导入镜像并启动
#   ./scripts/run-image.sh                                      # 镜像已在时，直接启动
#   ./scripts/run-image.sh --dry-run                            # 只渲染最终配置，不启动
#   ./scripts/run-image.sh --logs --follow                      # 跟踪日志
#   ./scripts/run-image.sh --ps                                 # 查看状态
#   ./scripts/run-image.sh --down                               # 停止并移除
#
# 环境变量：COMPOSE_FILE / ENV_FILE
# =============================================================================
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

LOAD_TAR=""
ENV_FILE="${ENV_FILE:-.env}"
COMPOSE_FILE="${COMPOSE_FILE:-docker-compose.yml}"
ACTION="up"
FOLLOW=0
DRY_RUN=0

usage() {
    cat <<'EOF'
用法: run-image.sh [选项]

  --load <tar>        先 docker load -i <tar> 导入镜像，再启动
  --env-file <path>   指定 .env 路径（默认同目录 .env）
  --compose-file <p>  指定 compose 文件（默认 docker-compose.yml）
  --down              停止并移除容器（docker compose down）
  --restart           重启容器（docker compose restart）
  --ps                查看容器状态（docker compose ps）
  --logs              查看日志（加 --follow 持续跟踪）
  --follow            与 --logs 连用，持续输出
  --dry-run           只渲染最终 compose 配置（docker compose config），不启动
  -h, --help          显示本帮助

配置请写进 .env（BACKEND_URL / API_KEY / SERVED_MODEL / HOST_PORT 等）；本脚本不再
用命令行逐个传参，以与 docker-compose.yml 保持一致的单一配置源。
EOF
}

while [[ $# -gt 0 ]]; do
    case "$1" in
        --load)         LOAD_TAR="${2:-}"; shift 2 ;;
        --env-file)     ENV_FILE="${2:-}"; shift 2 ;;
        --compose-file) COMPOSE_FILE="${2:-}"; shift 2 ;;
        --down)         ACTION="down"; shift ;;
        --restart)      ACTION="restart"; shift ;;
        --ps)           ACTION="ps"; shift ;;
        --logs)         ACTION="logs"; shift ;;
        --follow)       FOLLOW=1; shift ;;
        --dry-run)      DRY_RUN=1; shift ;;
        -h|--help)      usage; exit 0 ;;
        *) echo "[run] 未知参数: $1" >&2; usage >&2; exit 2 ;;
    esac
done

if ! command -v docker >/dev/null 2>&1; then
    echo "[run] 未找到 docker，请先安装" >&2
    exit 1
fi

# 选择 compose 命令：优先 v2 插件（docker compose），回退 v1 独立版（docker-compose）
if docker compose version >/dev/null 2>&1; then
    COMPOSE=(docker compose)
elif command -v docker-compose >/dev/null 2>&1; then
    COMPOSE=(docker-compose)
else
    echo "[run] 未找到 docker compose(v2) 或 docker-compose(v1)，请先安装" >&2
    exit 1
fi

if [[ ! -f "$COMPOSE_FILE" ]]; then
    echo "[run] 未找到 compose 文件: ${ROOT}/${COMPOSE_FILE}" >&2
    exit 1
fi

# ---- 导入镜像 ----
if [[ -n "$LOAD_TAR" ]]; then
    if [[ ! -f "$LOAD_TAR" ]]; then
        echo "[run] 镜像包不存在: $LOAD_TAR" >&2
        exit 1
    fi
    echo "[run] 导入镜像 ${LOAD_TAR} ..."
    docker load -i "$LOAD_TAR"
fi

# ---- up / restart / dry-run 前确保 .env 就绪（BACKEND_URL 等必填项都在里面）----
if [[ "$ACTION" == "up" || "$ACTION" == "restart" || "$DRY_RUN" == "1" ]]; then
    if [[ ! -f "$ENV_FILE" ]]; then
        if [[ -f ".env.example" ]]; then
            cp .env.example "$ENV_FILE"
            echo "[run] 已从 .env.example 生成 ${ENV_FILE}。" >&2
            echo "[run] 请编辑其中的 BACKEND_URL / API_KEY / SERVED_MODEL 后，重新执行本脚本。" >&2
            exit 1
        fi
        echo "[run] 未找到 ${ENV_FILE}，且无 .env.example 模板可复制" >&2
        exit 1
    fi
fi

# 统一带上 -f；--env-file 仅在文件存在时追加（down/ps/logs 无需 .env 也能工作）
compose_base=("${COMPOSE[@]}" -f "$COMPOSE_FILE")
if [[ -f "$ENV_FILE" ]]; then
    compose_base+=(--env-file "$ENV_FILE")
fi

# ---- dry-run：只渲染最终配置（含 .env 插值），便于上线前核对 ----
if [[ "$DRY_RUN" == "1" ]]; then
    echo "[run] dry-run：渲染 ${COMPOSE_FILE}（含 ${ENV_FILE} 插值）"
    "${compose_base[@]}" config
    exit 0
fi

case "$ACTION" in
    up)
        echo "[run] 启动适配层：${COMPOSE[*]} -f ${COMPOSE_FILE} up -d"
        "${compose_base[@]}" up -d
        echo
        "${compose_base[@]}" ps
        cat <<EOF
[run] 已启动。常用命令：
  状态：     ${COMPOSE[*]} -f ${COMPOSE_FILE} ps
  日志：     ./scripts/run-image.sh --logs --follow
  就绪探针： curl http://127.0.0.1:<HOST_PORT>/healthz   （backend_alive=true 即已连通内网 Omni）
  停止：     ./scripts/run-image.sh --down
  Java 侧：  把智能体 url 改为 ws://<本机IP>:<HOST_PORT>/api-ws/v1/realtime，即可零改动接入
EOF
        ;;
    down)
        "${compose_base[@]}" down
        ;;
    restart)
        "${compose_base[@]}" restart
        ;;
    ps)
        "${compose_base[@]}" ps
        ;;
    logs)
        if [[ "$FOLLOW" == "1" ]]; then
            "${compose_base[@]}" logs -f --tail=200
        else
            "${compose_base[@]}" logs --tail=200
        fi
        ;;
esac
