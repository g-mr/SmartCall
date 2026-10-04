# Qwen3-Omni WebSocket 适配层（v3ws）

把内网**已部署**的 Qwen3-Omni 模型（任意 OpenAI 兼容的 HTTP 音频端点）包装成
**阿里云百炼 Omni Realtime V3 协议的 WebSocket 服务端**，使 `smart-aster` 的
`BailianRealtimeOmniV3Adapter` / `BailianRealtimeOmniV3Session` **零代码改动**即可从
公有云百炼切换到内网模型，并完整保留电话场景的全部实时能力。

> 一句话：**这是一个纯 CPU 的轻量 WS 协议中间件。Java 侧只改智能体的 `url`，
> 其余全部不动；模型侧也无需任何改动——它只要在内网提供一个 OpenAI 兼容的
> HTTP 端点即可。适配层定位可信内网、不做客户端接入鉴权。**

> Qwen3-Omni 是端对端多模态模型，**原生自带 ASR 与 TTS**，因此本适配层不引入任何
> 外部语音组件；用户语音转写直接复用同一个内网 Omni 模型完成（`asr.provider=omni`）。

---

## 1. 为什么需要它

内网的 Omni 模型对外提供的是 **HTTP `/v1/chat/completions`（SSE 流式）**：一次请求、
一整段回复；而现有 Java 链路依赖的是一套**长连接双向事件协议**：

| 现有链路依赖 | HTTP 推理接口是否天然具备 |
| --- | --- |
| 服务端 VAD 上报 `speech_started` / `speech_stopped`（打断的唯一触发点） | 无 |
| 上行音频分帧持续投喂、按静音自动断句成轮 | 无 |
| 下行音频边生成边推、可随时中止（barge-in） | 无（只能整段返回） |
| 用户侧语音转写回调（音文对账、关键字拦截） | 无（需自行调用模型转写） |
| Function Calling 请求下发 + 结果回传后续答 | 需自行编排多轮 |
| 系统指令注入 / 原文播报（`response.create.instructions`） | 需自行构造消息 |

本适配层在中间补齐这些能力：**协议翻译 + 服务端 VAD + 轮次状态机 + 流式下发与打断 +
端对端 ASR 复用 + 工具调用编排**。它**不部署、不启动、不管理模型**——只把模型已有的
HTTP 接口"翻译"成 Java 侧期待的双向实时协议。

---

## 2. 架构与数据流

```
  电话侧                    Java 侧（不改）                     本适配层（纯 CPU）         内网 Omni 服务（已部署）
┌─────────┐  8kHz PCM  ┌──────────────────────────┐  16kHz PCM ┌──────────────────┐  HTTP  ┌──────────────────┐
│Asterisk │ ─────────> │ BailianRealtimeOmniV3     │ ─────────> │ v3ws             │ ─────> │ OpenAI 兼容端点   │
│AudioSock│            │ Session (DashScope SDK)   │   WS 长连接 │  · VAD 断句       │  SSE   │ Qwen3-Omni        │
│         │ <───────── │  · upsample2x 8k→16k      │ <───────── │  · 端对端 ASR     │ <───── │ backend.base_url  │
└─────────┘  8kHz PCM  │  · AudioPacer 匀速播放     │  24kHz PCM │  · 轮次/打断编排   │  音频   └──────────────────┘
                       └──────────────────────────┘            └──────────────────┘
```

适配层与模型侧**职责完全解耦**：适配层是纯 CPU 的协议中间件，模型侧只需在内网提供
一个可访问的 HTTP 端点（地址填进 `backend.base_url`）。二者可同机也可分机。本 README
**只涉及适配层的部署，不涉及模型侧的任何操作**。

**采样率链路是硬约束，不可改**：`BailianRealtimeOmniV3Adapter` 中
`INPUT_RATE = 16000` / `OUTPUT_RATE = 24000` 是常量；Java 侧上行已把 8kHz 电话音频
2 倍线性升采样为 16kHz，下行播放器按 24kHz 降回 8kHz。适配层两端严格对齐这两个值。

**握手方式**（DashScope Java SDK 的固定行为，适配层完全照做）：

- 地址 = `智能体.url` + `"?model="` + `智能体.model`
- 请求头 `Authorization: Bearer <智能体.api_key>`：Java SDK 总会带上，但**适配层不校验、原样忽略**（定位可信内网、免鉴权）
- **不携带** `Sec-WebSocket-Protocol`

---

## 3. 目录结构

```
v3ws/
├── app/
│   ├── __main__.py            # 进程入口：参数解析、日志、uvicorn 启动
│   ├── config.py              # 配置模型 + YAML/环境变量三级加载
│   ├── audio.py               # PCM 工具：重采样、WAV 打包/解包、Base64、声道降混
│   ├── server.py              # Starlette 应用、WS 握手（内网免鉴权）、并发闸门、会话管理
│   ├── protocol/
│   │   ├── events.py          # 事件常量与构造器（严格对齐 Java dispatch）
│   │   └── session_model.py   # 会话状态、turn_detection、tools 格式转换
│   ├── vad/detector.py        # 服务端 VAD：silero → webrtc → energy 三级回退 + 轮次聚合
│   ├── asr/transcriber.py     # 用户语音转写：omni（复用端对端模型）/ none
│   ├── backend/
│   │   ├── base.py            # 推理后端 SPI（TurnRequest / TurnChunk）
│   │   ├── openai_http.py     # 内网 OpenAI 兼容端点客户端（SSE 流式解析）
│   │   └── mock.py            # 本地回环后端，无模型联调用
│   └── session/
│       ├── history.py         # 多模态对话历史与压缩
│       ├── response_runner.py # 单次响应的流式下发、节流、中止
│       └── omni_session.py    # 会话编排主体：轮次状态机、打断、工具、指令注入
├── config/adapter.yaml        # 全量配置（含逐项说明）
├── scripts/
│   ├── build-image.sh         # 构建机（联网）：构建镜像 + 导出 tar
│   ├── run-image.sh           # 内网机（离线）：导入 tar + docker compose 启动
│   ├── start.sh               # Linux 裸机启动（建 venv、装依赖、自检、启动）
│   ├── start.ps1              # Windows 开发机本地联调（可选）
│   └── v3ws.service           # systemd 单元样例
├── tests/
│   ├── unit_checks.py         # 19 项纯函数单元校验（无网络、无模型）
│   ├── mock_smoke.py          # 10 场景端到端 WS 冒烟（真实 uvicorn + 真实客户端）
│   └── java_sdk_probe.py      # 现场验收探针：连真实实例，输出协议一致性报告
├── tools/
│   ├── check.py               # 编译 + 关键符号自检
│   └── healthcheck.py         # 容器存活探针
├── docker-compose.yml         # 生产编排：仅适配层服务，参数由 .env 驱动
├── .env.example               # 部署参数模板（复制为 .env 后按现场填写）
├── requirements.txt
└── Dockerfile
```

---

## 4. 快速开始：无模型验证 Java 侧零改动（约 5 分钟）

`mock` 后端不需要模型、不需要 GPU，但**协议时序与真实链路完全一致**，可用来先确认
Java 侧接线正确，再切到内网真实模型。以下命令均在 Linux 上执行（与生产环境一致）。

```bash
cd smart-aster/src/main/python/v3ws
bash scripts/start.sh --mock            # 首次会自动建 .venv 并安装依赖
```

看到日志 `[v3ws] 监听 ws://0.0.0.0:8090/api-ws/v1/realtime, 推理后端=mock` 即就绪。
另开一个终端跑验收探针：

```bash
.venv/bin/python tests/java_sdk_probe.py \
    --url ws://127.0.0.1:8090/api-ws/v1/realtime --seconds 25 --speak "感谢您的来电，再见。" --interrupt
```

末尾出现 `[OK] 未发现协议问题：Java 端 BailianRealtimeOmniV3Adapter 可零改动接入` 即通过。

然后把智能体的 `url` 指向这台机器（见[第 6 节](#6-java-侧集成零改动)），直接打通真实电话。

> Windows 开发机如需本地联调，可改用 `scripts/start.ps1 -Mock`；但这只是开发便利，
> **生产部署一律以 Linux 为准**（见第 5 节）。

---

## 5. 生产部署（Linux）：构建机打镜像 → 内网机 compose 运行

适配层是**纯 CPU 的独立中间件**，交付形态就是一个 Docker 镜像，生产统一用
`docker-compose.yml` 编排。整体分两台机器、两个阶段：

- **构建机（能联网）**：`build-image.sh --save` 构建镜像并导出 tar；
- **内网运行机（离线）**：`docker load` 导入 tar，再由 `run-image.sh`（内部即
  `docker compose up -d`）拉起服务。

所有现场参数（后端地址、上游密钥、模型名映射等）集中在内网机的 `.env`，改配置不动编排文件。
**全程不涉及模型侧**——内网只需已有一个可访问的 Omni HTTP 端点。

### 5.1 前提

- **内网运行机**已装 Docker 与 Compose（`docker compose version` 或 `docker-compose version`
  任一可用即可，脚本会自动探测 v2 插件 / v1 独立版）；纯 CPU，1~2 核即可起步。
- 内网 Omni 模型已部署并暴露 OpenAI 兼容 HTTP 端点，记下地址，例如
  `http://10.0.0.12:8091/v1`（即 `.env` 里的 `BACKEND_URL`）；
- 该端点注册的模型名（即 `.env` 里的 `SERVED_MODEL`），用于与 Java 侧固定模型名做映射。

> 想确认地址填对，可在能访问它的机器上 `curl <BACKEND_URL>/models`，应能列出
> `SERVED_MODEL`。这一步只是核对连通性，**不属于适配层的部署内容**。

### 5.2 构建机（联网）：构建镜像并导出 tar

```bash
cd smart-aster/src/main/python/v3ws
# 首次执行前赋予脚本可执行权限
chmod +x scripts/*.sh
./scripts/build-image.sh --save                 # 产出 dist/v3ws-adapter-1.0.0.tar
# 选装精度更高的 Silero VAD（含 torch，镜像显著变大）：
./scripts/build-image.sh --vad silero --save
# 走内网 pip 私服：
PIP_INDEX_URL=https://mirrors.corp/pypi/simple ./scripts/build-image.sh --save
```

镜像默认只装轻量的 WebRTC VAD（数十 KB），纯 CPU 运行时体积约 200MB。ASR 复用内网
Omni 模型（`asr.provider=omni`），**镜像内不含任何外部语音模型或推理框架**。

> **完全离线构建**（构建机也不能联网时）：先在别处
> `pip download -r requirements.txt -d ./wheels --python-version 311 --only-binary=:all:`，
> 把 `wheels/` 放进本目录后
> `PIP_ARGS="--no-index --find-links /wheels" ./scripts/build-image.sh --save`。

**把镜像 tar 与部署文件一起拷进内网运行机**（scp / U 盘 / 制品库皆可）——内网机只靠这几样即可起服务：

```bash
scp dist/v3ws-adapter-1.0.0.tar docker-compose.yml .env.example user@10.0.0.11:/opt/v3ws/
scp -r scripts user@10.0.0.11:/opt/v3ws/
```

### 5.3 内网运行机（离线）：导入镜像并 compose 启动

```bash
cd /opt/v3ws
cp .env.example .env       # 由模板生成现场配置
vi .env                    # 至少填 BACKEND_URL / SERVED_MODEL（连云端点再填 BACKEND_API_KEY）
chmod +x scripts/*.sh
./scripts/run-image.sh --load v3ws-adapter-1.0.0.tar   # docker load 导入 + docker compose up -d
```

`run-image.sh` 只做两件事：①（带 `--load` 时）`docker load -i` 导入镜像；②`docker compose up -d`
读 `docker-compose.yml` + `.env` 拉起适配层。等价于手工执行：

```bash
docker load -i v3ws-adapter-1.0.0.tar
docker compose --env-file .env up -d
```

镜像已在内网时（如二次启动），省去 `--load` 直接 `./scripts/run-image.sh` 即可。上线前想先核对
最终生效配置（含 `.env` 插值）而不真正启动，用 `./scripts/run-image.sh --dry-run`。

### 5.4 启动后自检

```bash
docker compose ps                    # STATUS 应为 Up (healthy)
docker compose logs -f adapter       # 应看到「监听 ws://0.0.0.0:8090/...」
curl http://10.0.0.11:8090/healthz   # backend_alive=true 说明已连通内网 Omni 端点
# 协议探针（镜像内自带 tests/）：适配层内网免鉴权，无需 --api-key
docker compose exec adapter python tests/java_sdk_probe.py \
    --url ws://127.0.0.1:8090/api-ws/v1/realtime \
    --seconds 25 --speak "感谢您的来电，再见。" --interrupt
```

日常运维统一走脚本：`./scripts/run-image.sh --ps` / `--logs --follow` / `--restart` / `--down`。

### 5.5 配置项（`.env`）

`.env` 用简短名，`docker-compose.yml` 的 `environment` 段会把它们映射到容器内的 `V3WS_*`
分层配置。改这些值后 `./scripts/run-image.sh --restart`（或 `docker compose up -d`）即生效：

| `.env` 变量 | 映射到容器内 | 默认 | 说明 |
| --- | --- | --- | --- |
| `BACKEND_URL` | `V3WS_BACKEND__BASE_URL` | 无（**必填**） | 内网 Omni HTTP 端点，如 `http://10.0.0.12:8091/v1` |
| `BACKEND_API_KEY` | `V3WS_BACKEND__API_KEY` | `EMPTY` | **适配层→上游模型**的鉴权 key；自部署端点通常免校验留 `EMPTY`，连百炼等云端点必须填真实 Key，否则上游 401 |
| `SERVED_MODEL` | `V3WS_MODEL__DEFAULT_MODEL` | `qwen3-omni` | 上游注册模型名；适配层一律用它请求上游，忽略客户端握手传来的 `?model=` |
| `TOOLS_ENABLED` | `V3WS_BACKEND__TOOLS_ENABLED` | `true` | 工具透传开关：`false` 时不向模型发送任何工具参数（降级普通对话）；`true` 时推理服务须加 `--enable-auto-tool-choice --tool-call-parser` |
| `HOST_PORT` | 宿主机端口映射 | `8090` | 对外 WS 端口，Java `url` 用它 |
| `MAX_SESSIONS` | `V3WS_SERVER__MAX_SESSIONS` | `32` | 并发闸门，超限以 `1013` 拒绝握手 |
| `IMAGE` / `TAG` | 镜像名与标签 | `smartcall/v3ws-adapter` / `1.0.0` | 须与 `build-image.sh` 产出一致 |
| `CONTAINER_NAME` | 容器名 | `v3ws-adapter` | — |

> 需调 VAD / 历史 / 输出等高级项时，把本地 `config/adapter.yaml` 挂进容器覆盖镜像内默认
> （取消 `docker-compose.yml` 里 `volumes` 段注释即可）；`V3WS_*` 环境变量优先级高于该文件。
> ⚠ `.env` 含上游密钥（`BACKEND_API_KEY`），已在 `.gitignore` 忽略，**切勿提交**；模板 `.env.example` 只放占位符，可提交。

### 5.6 备选：裸机 / 虚拟机 + systemd

不便用 Docker 时，可直接在主机上跑（`start.sh` 会建 venv、装依赖、自检后启动）：

```bash
sudo mkdir -p /opt/smartcall && sudo cp -r v3ws /opt/smartcall/
sudo useradd --system --home-dir /opt/smartcall/v3ws --shell /usr/sbin/nologin v3ws
sudo chown -R v3ws:v3ws /opt/smartcall/v3ws
sudo -u v3ws bash /opt/smartcall/v3ws/scripts/start.sh --install-only   # 建 venv + 装依赖

# 现场参数（后端地址、上游模型名）写这里，改配置不必动单元文件
sudo mkdir -p /etc/smartcall
sudo tee /etc/smartcall/v3ws.env <<'EOF'
V3WS_BACKEND__BASE_URL=http://10.0.0.12:8091/v1
V3WS_MODEL__DEFAULT_MODEL=<上游注册的模型名>
EOF

sudo cp /opt/smartcall/v3ws/scripts/v3ws.service /etc/systemd/system/
sudo systemctl daemon-reload && sudo systemctl enable --now v3ws
journalctl -u v3ws -f
```

> **内网离线装依赖**：先 `pip download -r requirements.txt -d ./wheels --python-version 311
> --only-binary=:all:`，拷进内网后在 venv 内 `pip install --no-index --find-links ./wheels
> -r requirements.txt`。
> ⚠ `requirements.txt` **首行的 `# -*- coding: utf-8 -*-` 不可删除**：中文 / GBK
> locale 下 pip 按本地编码解码该文件，缺少这个 PEP 263 声明会直接 `UnicodeDecodeError`。

### 5.7 经 Nginx 反向代理（公网暴露的安全边界在这里，不在适配层）

**适配层定位可信内网、不做任何客户端接入鉴权**（`Authorization` 头原样忽略），因此
**严禁直接暴露到公网**。若确需公网访问，必须由前置的 Nginx / WAF 承担全部安全职责：

- **TLS 终止**：对外提供 `wss://`，证书在 Nginx 侧终结，适配层内部仍走明文 `ws://`；
- **访问控制**：来源 IP 白名单 / mTLS 客户端证书 / OAuth2-Proxy 等，身份校验在此层完成；
- **限流与防护**：连接数限速、`limit_req`、WAF 规则，抵御滥用与攻击。

WebSocket 必须显式升级，且超时要放到通话时长以上：

```nginx
location /api-ws/v1/realtime {
    proxy_pass http://127.0.0.1:8090;
    proxy_http_version 1.1;
    proxy_set_header Upgrade    $http_upgrade;
    proxy_set_header Connection "upgrade";
    proxy_read_timeout 3600s;                             # 默认 60s 会掐断长通话
    proxy_send_timeout 3600s;
    proxy_buffering off;                                  # 缓冲会累积音频分片、放大延迟
    # 访问控制在此层实现（示例：仅放行可信来源），适配层自身不校验身份
    # allow 10.0.0.0/8; deny all;
}
```

若反代改写了路径前缀，`server.accept_any_path: true`（默认）会额外挂一条通配 WS 路由兜底。

---

## 6. Java 侧集成（零改动）

### 6.1 改什么

配置来自 `call_agent` 表（后台「智能体」菜单，实体 `AgentDO`）。**只改两列**：

| 列 | 原值（公有云百炼） | 改为（内网适配层） | 说明 |
| --- | --- | --- | --- |
| `provider` | `dashscope` | **`dashscope` 保持不变** | 路由到 `BailianRealtimeOmniV3Adapter` 的键 |
| `model` | `qwen3-omni-flash-realtime` | **保持不变** | `supports()` 只认这个名字（见下） |
| `url` | 空（走厂商默认地址） | `ws://<内网IP>:8090/api-ws/v1/realtime` | 唯一必改项 |
| `api_key` | 百炼 API Key | 任意值 / 留空均可 | 适配层内网免鉴权、不校验该头；Java SDK 仍会带 `Authorization`，被原样忽略 |
| `voice` / `instructions` / `greeting` / `turn_detection_threshold` / `silence_duration_ms` / `tools` | — | **全部保持不变** | 适配层逐项支持 |

`BailianRealtimeOmniV3Adapter.supports()` 是**精确小写匹配**，只认这两个名字：

```java
static final Set<String> OMNI_MODELS = Set.of(
        "qwen3-omni-flash-realtime", "qwen-omni-turbo-realtime");
```

所以 Java 侧的 `model` 保持云模型名即可、**无需**改成内网真实模型名——适配层是内网模型的
统一入口：握手时无论收到 `?model=` 是什么，请求上游时都**一律改用** `model.default_model`
（部署侧即 `.env` 的 `SERVED_MODEL`）；客户端传来的模型名只用于日志留痕，不参与上游请求。

### 6.2 SQL 示例

```sql
-- 单个智能体切到内网
UPDATE call_agent
SET url     = 'ws://10.0.0.11:8090/api-ws/v1/realtime',
    api_key = 'ignored-by-adapter'   -- 适配层内网免鉴权，此值仅占位、不被校验
WHERE id = 123456789 AND delete_time = 0;

-- 灰度：先建一个内网智能体副本，与云上版本并存，按呼出路由分流
INSERT INTO call_agent (id, name, provider, model, voice, api_key, url, greeting,
                        instructions, turn_detection_threshold, silence_duration_ms,
                        status, create_user, tenant_code)
SELECT 987654321, CONCAT(name, '-内网'), provider, model, voice,
       'ignored-by-adapter',   -- 适配层内网免鉴权，此值仅占位、不被校验
       'ws://10.0.0.11:8090/api-ws/v1/realtime',
       greeting, instructions, turn_detection_threshold, silence_duration_ms,
       status, create_user, tenant_code
FROM call_agent WHERE id = 123456789 AND delete_time = 0;

-- 回滚：url 置空即回到公有云百炼默认地址
UPDATE call_agent SET url = NULL WHERE id = 987654321;
```

### 6.3 为什么不用改代码

`BailianRealtimeOmniV3Session` 构造 SDK 客户端时已经把 `url` 透传给了 DashScope SDK：

```java
.url(Fc.isNotBlank(config.getUrl()) ? config.getUrl() : null)
```

SDK 拿到自定义 `url` 后就用它拼握手地址，其余报文结构、事件回调、采样率、
`AudioPacer`、打断逻辑全部沿用原实现。适配层是**按这份实现逐字对齐**写的，
不是"大致兼容"——见[第 8 节](#8-协议契约对照)与 `tests/mock_smoke.py` 的可执行验证。

---

## 7. 配置参考

配置文件 `config/adapter.yaml`（逐项都有注释）。三级优先级：

```
config/adapter.yaml  <  V3WS_* 环境变量  <  命令行参数（--host/--port/--log-level/--workers）
```

环境变量按字段路径映射，**双下划线分隔层级**，容器/字典值用 JSON：

```bash
V3WS_SERVER__PORT=8090
V3WS_BACKEND__BASE_URL=http://10.0.0.12:8091/v1
V3WS_MODEL__DEFAULT_MODEL=Qwen/Qwen3-Omni-30B-A3B-Instruct
```

查看最终生效配置（密钥自动脱敏）：

```bash
python -m app --config config/adapter.yaml --print-config
```

### 关键项速查

| 配置项 | 默认 | 说明 |
| --- | --- | --- |
| `server.path` | `/api-ws/v1/realtime` | 百炼官方路径，Java 侧 url 直接填到这个路径 |
| `server.max_sessions` | `32` | 并发闸门，超限以 `1013 Try Again Later` 拒绝握手 |
| `server.session_idle_timeout_s` | `900` | 无任何上行事件的空闲回收；通话中音频持续上送不会触发 |
| `model.default_model` | `Qwen/Qwen3-Omni-30B-A3B-Instruct` | 上游模型名；适配层一律用它请求上游、忽略客户端 `?model=`（部署侧由 `SERVED_MODEL` 注入）|
| `model.input_sample_rate` | `16000` | **不可改**，Java 侧硬编码 |
| `model.output_sample_rate` | `24000` | **不可改**，Java 侧硬编码 |
| `backend.provider` | `openai_http` | `mock` 用于无模型联调 |
| `backend.base_url` | `http://127.0.0.1:8091/v1` | 指向内网 Omni HTTP 端点 |
| `backend.max_concurrent_requests` | `32` | 单后端并发上限，超出的会话在适配层内排队而非打爆推理侧 |
| `backend.audio_input_style` | `audio_url` | 音频入参风格：`audio_url`(自部署 vLLM-Omni) / `input_audio`(OpenAI 原生) / `dashscope`(百炼)；同上 |
| `backend.extra_body` | `{}` | 透传框架自定义字段，如 `chat_template_kwargs:{enable_thinking:false}` 降首包延迟 |
| `backend.tools_enabled` | `true` | 是否透传客户端注册的 tools；`false` 时请求体不落任何工具参数（部署侧即 `.env` 的 `TOOLS_ENABLED`） |
| `vad.provider` | `auto` | `auto` 按 silero → webrtc → energy 探测 |
| `vad.min_speech_ms` | `250` | 短于此时长的语音段按噪声丢弃，抑制咳嗽/敲击误打断 |
| `asr.provider` | `omni` | 复用内网 Omni 模型转写（端对端能力，无外部依赖）；`none` 关闭 |
| `asr.pre_response_wait_ms` | `600` | 转写先于 `response.created` 下发的最长等待，给关键字拦截器抢跑取消的机会 |
| `history.max_turns` | `16` | 超出按轮次组 FIFO 丢弃，且保证 `tool_calls` 与其结果永不被拆散 |
| `history.keep_user_audio` | `false` | 旧轮音频在转写到达后就地替换为文本，长通话 prefill 成本可控 |
| `output.pacing_enabled` | `true` | 近似实时节流。Java `AudioPacer` 待发队列上限 1000 块，超限即丢块 |
| `output.delta_chunk_ms` | `100` | 下行音频分片时长 |

### VAD 与 ASR 说明

**VAD**：Java 侧强依赖 `speech_started`（打断的唯一触发点）与 `speech_stopped`（轮次驱动），
必须开在服务端。VAD 在**适配层进程内**运行，与模型侧无关：

| provider | 依赖 | 体积 | 建议 |
| --- | --- | --- | --- |
| `silero` | `silero-vad` + `onnxruntime` + `torch` | ≈1GB | 精度最佳，CPU 充裕时首选 |
| `webrtc` | `webrtcvad-wheels` | 数十 KB | **内网 CPU 机器推荐**（镜像默认），无编译依赖 |
| `energy` | 无 | 0 | 零依赖兜底，仅联调用（嘈杂线路易误触发） |

**ASR**：Qwen3-Omni 端对端自带 ASR，适配层**直接复用同一个内网 Omni 模型**产出用户侧
转写，无需任何外部转写模型或依赖。Java 侧对转写依赖极强——通话记录音文对账、关键字型
技能拦截器、静默监控复位全靠它，因此默认开启（`provider=omni`）。

| provider | 说明 |
| --- | --- |
| `omni` | **默认**。复用内网 Omni 模型多跑一次「只转写、不作答」的纯文本生成，零额外组件 |
| `none` | 不转写。音文对账与关键字拦截会失效，仅限联调 |

---

## 8. 协议契约对照

### 8.1 上行（Java → 适配层）

| 事件 | 适配层行为 |
| --- | --- |
| `session.update` | 合并 modalities / voice / instructions / `input_audio_format` / `output_audio_format` / `turn_detection` / `input_audio_transcription` / `tools`，回 `session.updated` |
| `input_audio_buffer.append` | 音频字段名是 **`audio`**（不是 OpenAI 的 `delta`）；入 VAD 与轮次缓冲 |
| `input_audio_buffer.commit` | 手动成轮（服务端 VAD 开启时通常用不到） |
| `input_audio_buffer.clear` | 清空未成轮缓冲 |
| `conversation.item.create` | `function_call_output` 回传工具结果，随后自动续答 |
| `response.create` | 主动发起响应；`response.instructions` 用于系统指令注入 / 原文播报 |
| `response.cancel` | 打断当前响应 |
| `session.finish` | 回 `session.finished` 并主动关闭连接 |

未识别的事件会被忽略并告警一次（同类不重复刷屏），不会中断通话。

### 8.2 下行（适配层 → Java）

| 事件 | Java 侧消费者 / 关键约束 |
| --- | --- |
| `session.created` | **必须是首个事件且带 `session.id`**，否则 SDK `onMessage` 抛 NPE 中断读线程 |
| `session.updated` | 回显 id / voice / turn_detection / tools |
| `input_audio_buffer.speech_started` | `onUserSpeechStarted` → barge-in 全链路的唯一触发点 |
| `input_audio_buffer.speech_stopped` | 轮次驱动 |
| `input_audio_buffer.committed` | 确认成轮 |
| `conversation.item.created` | 用户消息项落库 |
| `conversation.item.input_audio_transcription.completed` | 用户转写，音文对账 / 关键字拦截依赖 |
| `response.created` | **必须带 `response.id`**，同样缺失即 NPE |
| `response.audio.delta` | 音频字段名是 **`delta`**，内容为 **Base64 裸 PCM16 @24kHz**（不含 WAV 头） |
| `response.audio.done` | **必须早于 `response.done`**，否则 `handleBotAudioDone` 落不了 `botAudio` |
| `response.audio_transcript.delta` / `.done` | 机器人回复文本 |
| `response.function_call_arguments.delta` / `.done` | `.done` 必须齐备 `call_id` / `name` / `arguments`，否则 Java 无法回传结果 |
| `response.done` | `status` ∈ `completed` / `cancelled` / `incomplete` / `failed`；与 `response.created` **严格配对** |
| `error` | 无活跃响应时收到 `response.cancel`，必须回 `error.param=response.cancel` + `error.code=invalid_value`，Java `isBenignCancelError` 靠这个组合识别良性竞态，否则会杀掉整通电话 |

### 8.3 已验证的不变式

`tests/mock_smoke.py` 的 10 个场景把上述约束逐条写成了断言，包括：

- 完整语音轮次的 9 事件顺序（`speech_started` → … → `response.done`）
- `audio.delta` 是裸 PCM、偶数字节、不含 `RIFF` 头
- 正常轮次终态必须是 `completed`（否则 Java `isResponseTruncated` 会误判为被打断）
- 打断后终态 `cancelled` 且纪元过期的音频分片不再外泄
- 空闲 `response.cancel` 回良性错误；待应答窗口取消后 `created`/`done` 仍配对且会话可继续
- 播报抢占产生 `['cancelled','completed']` 两个终态
- Function Calling 三字段齐备，且转写早于 `response.created`
- 3 路并发全部 `completed`

---

## 9. 能力矩阵

| 能力 | 支持 | 实现要点 |
| --- | --- | --- |
| 双向语音通话 | ✅ | 上行 16kHz PCM 成轮 → 推理；下行按 `output.delta_chunk_ms` 分片 + 近似实时节流 |
| 实时语音转文字（ASR 回调） | ✅ | 复用端对端 Omni 模型，转写可先于 `response.created` 下发（`asr.pre_response_wait_ms`）以支持关键字抢跑拦截 |
| Function Calling | ✅ | Realtime 扁平 `{type,name,description,parameters}` → Chat Completions 嵌套 `{type,function:{...}}`；结果回传后自动续答 |
| 会话打断 / Cancel Response | ✅ | 「作废音频纪元 + 取消生产者任务」双管：先即时静音，再释放推理侧算力 |
| 系统指令注入 | ✅ | `response.create.instructions`；保留对话历史，指令作为末尾 system 消息实现单轮覆写 |
| 原文播报（speakText） | ✅ | 识别 Java 侧固定前缀，进入「不带历史、不带工具、低温采样」的原文朗读模式，确保挂机结束语一字不差 |
| 服务端 VAD | ✅ | 三级回退；进程级共享检测器 + 每帧 `reset_states()` 无状态化 + RLock，避免多会话互相污染 |
| 并发与背压 | ✅ | `server.max_sessions` 握手闸门 + `backend.max_concurrent_requests` 推理排队 |
| 长通话内存控制 | ✅ | 旧轮音频就地替换为转写文本，Base64 大对象随即可被 GC |

---

## 10. 联调与验收

三个层次，从快到慢：

```bash
# ① 结构自检：编译全部源码 + 校验关键符号（秒级，可进 CI / ExecStartPre）
python tools/check.py --strict

# ② 单元校验：19 项纯函数，覆盖 WAV 解包/重采样/配置与环境变量覆盖/工具格式转换/
#    VAD 成轮/历史压缩/后端双 choice 解析等（约 0.5s，无网络无模型）
python tests/unit_checks.py

# ③ 端到端冒烟：真实 uvicorn + 真实 WebSocket 客户端，10 场景逐字复刻 Java SDK 时序
python tests/mock_smoke.py            # 全部
python tests/mock_smoke.py voice      # 只跑名字含 voice 的场景
```

**上线前现场验收**（连内网真实实例，后端为内网 Omni 服务）：

```bash
# 合成语音跑 25 秒
python tests/java_sdk_probe.py --url ws://10.0.0.11:8090/api-ws/v1/realtime \
    --seconds 25

# 用真实录音 + 验证播报与打断
python tests/java_sdk_probe.py --url ws://10.0.0.11:8090/api-ws/v1/realtime \
    --audio ./user.wav --speak "感谢您的来电，再见。" --interrupt
```

探针逐事件打印时间轴，并输出**协议一致性报告**：事件计数、`created`/`done` 配对、
下行音频总时长、每个响应的首包延迟 TTFP、用户转写列表，以及问题清单
（`session.id` 缺失、`audio.delta` 奇数字节 / 含 RIFF 头、`audio.done` 晚于 `response.done`、
`status` 非法、`function_call` 字段缺失、非良性 `error` 等）。
退出码 0 = 未发现协议问题。

---

## 11. 后端 HTTP 响应解析注意事项

这几处是**照着 OpenAI 文档写就会踩空**的地方——多数 Omni 推理部署返回的音频形态与
原生 OpenAI 不同，适配层已按真实返回形态处理（与内网用哪个框架部署无关）：

1. **多模态响应可能是两个 `choice`，不是一个。**
   `modalities:["text","audio"]` 时，`choices[0].message.content` 是文本、
   `choices[1].message.audio.data` 是音频。只读 `choices[0]` 会得到"有文字没声音"。
   → `openai_http._parse_chunk` **遍历全部 choice**；`finish_reason` 多 choice 只认首个，
   避免被后到的覆盖。

2. **音频对象自带的 `transcript` 与文本 choice 内容重复。**
   → 按「先到的文本载体胜出」去重（`_push_text`），否则机器人转写会翻倍。

3. **`audio.data` 解码后可能是完整 WAV 容器，而协议要求下发裸 PCM。**
   RIFF 头若被当音频播放，会先炸出一声爆音。
   → `audio.wav_unwrap()` 手工游走 RIFF 块剥头，并以 `fmt` 块里的真实采样率为准。
   流式分片下只有首片带头，后续分片不是 RIFF 而原样返回，因此对分片流天然安全；
   块长字段在流式写入时常为 0 或 `0xFFFFFFFF`，故不用 `wave` 模块。

4. **用户音频入参风格因上游而异，选错直接被 400 拒。** `backend.audio_input_style` 三选一：
   - `audio_url`（默认）：自部署 vLLM-Omni 的 data-url `{"type":"audio_url","audio_url":{"url":"data:audio/wav;base64,..."}}`；
   - `input_audio`：OpenAI 原生，`data` 为**裸** wav-base64；
   - `dashscope`：**阿里云百炼(DashScope)兼容模式**，`type` 必须是 `input_audio`（百炼不认 `audio_url`），
     且 `data` 必须带**空 MIME** 前缀 `data:;base64,<wav-base64>`。
   → 连百炼必须 `dashscope`，否则上游报
   `400 Invalid value: audio_url. Supported values are: 'text','image_url','video_url' and 'video'.`

5. **`audio:{voice,format,language}` 合成参数在每个 `wants_audio` 轮次无条件注入。** `_build_payload` 固定下发
   `audio:{voice:<session.update 的 voice，空则回退 model.voice>, format:"wav", language:"zh"}`，不再有
   `audio_param`/`audio_format` 开关。⚠ 若上游自部署端点对未识别的 `audio` 字段严格校验，可能被请求体校验直接 400，
   首轮上线请留意适配层日志；音色与语言亦经顶层 `additional_information:{speaker,language}` 透传（CustomVoice）。

6. **音色。** Qwen3-Omni 内置音色：`Chelsie` / `Ethan` / `Nofish` / `Jennifer` / `Ryan` /
   `Katerina` / `Elias` / `Jada` / `Dylan`。`session.update` 的 `voice` 会覆盖 `model.voice`；
   实际能否生效取决于内网端点是否接受该参数（见第 5 点）。

首次接入新的内网端点时，建议先 `--print-config` 确认参数，再用 `java_sdk_probe.py` 跑一遍，
最后才放真实话务。

### 对接阿里云百炼（DashScope）兼容模式的组合参数

若 `backend.base_url` 指向百炼（公有云 `https://dashscope.aliyuncs.com/compatible-mode/v1`，
或专属实例 `https://<实例ID>.<地域>.maas.aliyuncs.com/compatible-mode/v1`），下列参数**必须成套设置**，缺一即报错或没声音：

| 参数 | 百炼取值 | 自部署 vLLM-Omni 默认 | 漏配的后果 |
| --- | --- | --- | --- |
| `backend.audio_input_style` | `dashscope` | `audio_url` | `400 Invalid value: audio_url` |
| `backend.api_key` | 真实百炼 API Key | `EMPTY` | `401 Invalid API-key` |
| `model.default_model`（`SERVED_MODEL`）| `qwen3-omni-flash` 等百炼模型名 | 推理侧注册名 | 模型不存在 |

`stream=true`、`modalities:["text","audio"]` 与 `audio:{voice,format:"wav",language:"zh"}` 合成参数均由适配层固定下发，无需配置。
经 docker compose 部署时，在 `.env` 设 `AUDIO_INPUT_STYLE=dashscope` 即可（合成参数已固定下发，无需再配）；
其中 `dashscope` 是**镜像内代码分支**，务必先 `scripts/build-image.sh` 重建镜像再 `up -d`。

> 生产环境若可直接用百炼 Realtime WebSocket，Java 侧原生即支持，无需经本适配层中转（少一跳、更低延迟）；
> 本适配层的价值在于把 Java 的百炼 Realtime 协议对接到**内网自部署**的 OpenAI 兼容 Omni 端点。

---

## 12. 排障

| 现象 | 排查方向 |
| --- | --- |
| Java 侧连不上 / 握手 403 | ① `url` 是否填到 `/api-ws/v1/realtime`；② 适配层内网免鉴权、不会因口令返回 403，若见 403 多半来自**前置 Nginx / WAF** 的访问控制；③ Nginx 是否正确透传了 `Upgrade` / `Connection` 头 |
| 握手被拒 `1013` | 并发已达 `server.max_sessions` 上限；查推理侧实际承载能力后调整，或扩容 |
| 接通后完全无声 | ① `curl <base_url>/models` 确认内网端点存活且注册名与 `model.default_model`（`SERVED_MODEL`）一致；② `GET /healthz` 看 `backend_alive`；③ 适配层日志搜 `response.done` 的 `status=failed` 与错误详情 |
| 有文字没声音 | 十有八九是内网端点把音频放在别的字段；用 `java_sdk_probe.py` 看是否收到 `audio.delta`，再对照[第 11 节](#11-后端-http-响应解析注意事项) |
| `400 Invalid value: audio_url` | 上游是阿里云百炼：`backend.audio_input_style` 必须为 `dashscope`（百炼只认 `input_audio` 且 `data` 带 `data:;base64,` 前缀）；改后须**重建镜像**，详见[第 11 节](#11-后端-http-响应解析注意事项) |
| 开头一声爆音 | 下行混进了 WAV 头。确认 `audio.wav_unwrap` 生效（探针会直接报"audio.delta 含 WAV 头"） |
| 打断不生效 | ① `vad.provider` 是否落到了 `energy`（日志有降级告警）；② `turn_detection.interrupt_response` 是否为 `true`；③ 电话线路噪声是否让 VAD 一直判定为有语音 |
| 频繁误打断 | 调高 `vad.threshold`、增大 `vad.min_speech_ms`；嘈杂线路建议上 `silero` |
| 回复被截断 | Java `AudioPacer` 待发队列上限 1000 块。确认 `output.pacing_enabled: true`，必要时调小 `output.pacing_max_lead_ms` |
| 通话记录里用户侧没文字 | `asr.provider=none`，或后端 `transcribe` 不可用；默认应为 `omni`（复用内网模型转写），查适配层日志有无「ASR 转写失败」告警 |
| 关键字拦截器不生效 | 转写晚于 `response.created`。调大 `asr.pre_response_wait_ms`（会等额增加应答延迟） |
| 中文日志乱码 / `UnicodeEncodeError` | 容器与 systemd 单元已强制 UTF-8；裸机请设 `PYTHONIOENCODING=utf-8` |
| 工具调用后没有续答 | 检查 Java 侧回传的 `conversation.item.create` 是否带齐 `call_id` 与 `output`；适配层日志会打印工具名与 callId |

两个 HTTP 端点可用于巡检：

```bash
curl http://<IP>:8090/          # 服务信息 + 生效配置（密钥脱敏）
curl http://<IP>:8090/healthz   # 会话统计 + backend_alive；后端不可用时返回 503
```

> `/healthz` 会连带探测推理后端，因此**只适合做就绪探针**（K8s readinessProbe）。
> 存活探针请用 `tools/healthcheck.py`（只判本进程能否应答），否则推理侧抖动会引发无谓重启。

---

## 13. 性能与容量

- **首包延迟（TTFP）** = VAD 断句（`silence_duration_ms`，默认 700ms）+ ASR 等待
  （`pre_response_wait_ms`，最多 600ms，可与推理并行）+ 模型首包。
  电话场景的可感延迟主要由前两项决定，**降延迟优先调这两个参数**，其次才是
  `backend.extra_body` 里关闭思考链（`chat_template_kwargs:{enable_thinking:false}`）。
- **并发**：适配层是 asyncio 单进程，CPU 开销集中在 Base64 编解码与重采样。
  实测瓶颈在推理侧。`server.max_sessions` 取「推理侧可承载并发路数」与
  「适配层 CPU 核数 × 4」的较小值。
- **横向扩容**：适配层无状态（会话状态全在连接内），可直接多实例 + 负载均衡。
  注意 WebSocket 需要会话粘滞——一通电话必须始终落在同一实例。
- **多进程**：`--workers N` 可在单机内起多个 uvicorn 进程；此时命令行覆盖项不生效，
  须改用 `V3WS_*` 环境变量或配置文件下发。

---

## 14. 已知边界

- **`asr.provider=omni`**（默认）会让内网 Omni 每轮多跑一次「只转写、不作答」的纯文本
  生成来产出用户转写——这是"复用端对端能力、零外部组件"的代价：不引入任何额外模型，
  但每轮多一次调用。转写与主应答可并行（`pre_response_wait_ms` 控制抢跑窗口）；推理侧
  算力紧张时，可据此评估并发上限。
- **`vad.provider=energy`** 对线路噪声毫无鲁棒性，只可用于联调。
- **`history.keep_user_audio=true`** 会让长通话的 prefill 成本与内存占用持续增长，
  仅在 `asr.provider=none` 时才建议开启。
- 适配层不实现 `semantic_vad`（`model_params.turnDetectionType`）；
  Java 侧下发该值时会回退到 `server_vad` 语义。
- **安全定位**：适配层是**可信内网的纯协议转换层**——不做客户端接入鉴权、不校验
  `Authorization` 头、不承担 TLS，只专注百炼 Omni Realtime V3 协议的透传与音频流处理。
  **严禁直接暴露公网**；如需公网访问，必须前置 Nginx / WAF 完成 TLS 终止（`wss://`）、
  访问控制与限流（见第 5.7 节），安全边界在前置层而非适配层自身。
- 本目录位于 `smart-aster/src/main/python/`，**不参与 Maven 构建**，是独立部署的
  Python 服务；`smart-aster` 的 jar 里不会包含它。
