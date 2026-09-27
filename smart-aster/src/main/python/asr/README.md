# Qwen3-ASR WebSocket 适配层（asr）

把内网**已部署**的开源 [Qwen3-ASR-1.7B](https://modelscope.cn/models/Qwen/Qwen3-ASR-1.7B)
（只提供 HTTP / SSE 接口）包装成**阿里云百炼 Omni Realtime 语音识别协议的 WebSocket 服务端**，
使 `smart-aster` 的 `DashScopeQwenAsrClient` **零代码改动**即可从公有云百炼切换到内网模型。

> 一句话：**这是一个纯 CPU 的轻量 WS 协议中间件。Java 侧只改一个配置项
> `ivr.dashscope.websocket-url`，其余全部不动；模型侧也无需任何改动——它只要在
> 内网提供一个 OpenAI 兼容的 HTTP 端点即可。适配层定位可信内网、不做客户端接入鉴权。**

---

## 1. 为什么需要它

开源 Qwen3-ASR 对外提供的是 **HTTP `/v1/chat/completions`（SSE 流式）**：一次请求、
一段音频、一串识别文本；而 `DashScopeQwenAsrClient` 依赖的是一套**长连接双向事件协议**
（DashScope SDK 的 `OmniRealtimeConversation`）：

| Java 侧 `DashScopeQwenAsrClient` 依赖 | 开源 Qwen3-ASR 的 HTTP 接口是否天然具备 |
| --- | --- |
| WebSocket 长连接、`appendAudio()` 持续投喂 PCM 分帧 | 无（只有一次性 HTTP 请求） |
| 服务端 VAD 自动断句、上报 `input_audio_buffer.speech_started` | 无 |
| `enableTurnDetection=true`：不主动 commit，等服务端判定一句话结束 | 无 |
| `conversation.item.input_audio_transcription.completed`（含 `transcript`） | 无（需自行把 SSE 文本拼成整句再回） |
| `session.created` / `session.updated` / `session.finished` 会话事件 | 无 |

本适配层在中间补齐这些能力：**WebSocket ⇄ HTTP SSE 协议翻译 + 服务端 VAD 断句 +
整句转写编排 + 中间预览下发**。它**不部署、不启动、不管理模型**——只把模型已有的
HTTP 接口"翻译"成 Java 侧期待的双向实时协议。

> ⚠ 与百炼云端 `qwen3-asr-flash-realtime` 的**真·实时流式 WebSocket** 不同：开源
> Qwen3-ASR 没有增量流式识别的 WS 协议，因此本适配层采用「**服务端 VAD 断句 →
> 一句话整段离线转写 → 回 `.completed`**」的方案，并在说话过程中周期性下发中间预览
> （`.text` 事件的 `stash`）以支撑 Java 侧的打断/关键字检测。对 Java 侧而言，
> 事件契约与百炼完全一致，无需感知底层差异。

---

## 2. 架构与数据流

```
  电话侧                Java 侧（不改）                    本适配层（纯 CPU）           内网 Qwen3-ASR（已部署）
┌─────────┐ 8kHz PCM ┌────────────────────────┐ WS 长连接 ┌──────────────────┐  HTTP  ┌────────────────────┐
│Asterisk │ ───────> │ DashScopeQwenAsrClient  │ ───────> │ asr (本服务)      │ ─────> │ vLLM OpenAI 兼容端点 │
│AudioSock│  Base64  │  (DashScope Omni SDK)   │  append  │  · 服务端 VAD 断句 │  SSE   │ Qwen3-ASR-1.7B      │
│         │          │  · appendAudio(3200B)   │          │  · 整句转写编排    │ <───── │ backend.base_url    │
└─────────┘          │  · onEvent 收 completed │ <─────── │  · 中间预览下发    │  文本   └────────────────────┘
                     └────────────────────────┘ 转录事件  └──────────────────┘
```

适配层与模型侧**职责完全解耦**：适配层是纯 CPU 的协议中间件，模型侧只需在内网提供
一个可访问的 HTTP 端点（地址填进 `BACKEND_URL`）。二者可同机也可分机。本 README
**只涉及适配层的部署，不涉及模型侧的任何操作**。

**握手方式**（DashScope Java SDK 的固定行为，适配层完全照做）：

- 地址 = `ivr.dashscope.websocket-url` + `"?model="` + `ivr.dashscope.asr-option.model`
- 请求头 `Authorization: Bearer <api_key>`：Java SDK 总会带上，但**适配层不校验、原样忽略**（可信内网）
- **不协商子协议**（不带 `Sec-WebSocket-Protocol`），否则握手失败

---

## 3. 目录结构

```
asr/
├── app/
│   ├── __init__.py           # 包元信息（__version__）
│   ├── __main__.py           # 进程入口：参数解析、日志、uvicorn 启动
│   ├── config.py             # 配置模型 + YAML/环境变量三级加载（前缀 ASRWS_）
│   ├── audio.py              # PCM 工具：Base64、重采样(8k→16k)、WAV 封装、RMS
│   ├── vad.py                # 服务端 VAD：silero → webrtc → energy 三级回退 + 轮次断句
│   ├── protocol.py           # 百炼 Omni Realtime ASR 事件常量与构造器（严格对齐 Java onEvent）
│   ├── backend.py            # Qwen3-ASR 后端 SPI：openai_http(SSE 流式) / mock(无 GPU 联调)
│   ├── session.py            # 单连接识别会话编排：VAD 断句 → 转写 → completed / 中间预览
│   └── server.py             # Starlette 应用、WS 握手（内网免鉴权）、并发闸门、会话管理
├── config/asr.yaml           # 全量配置（含逐项说明）
├── tests/smoke.py            # mock 后端协议冒烟测试（无需 GPU，CI 可跑）
├── tools/healthcheck.py      # 容器存活探针
├── docker-compose.yml        # 生产运行编排（仅编排、不构建）：参数由 .env 驱动
├── .env.example              # 部署参数模板（复制为 .env 后按现场填写）
├── requirements.txt
├── Dockerfile                # 运行镜像构建（独立 docker build，与 compose 解耦）
└── README.md
```

---

## 4. 快速开始：无模型验证 Java 侧零改动（约 3 分钟）

`mock` 后端不需要模型、不需要 GPU，但**协议时序与真实链路完全一致**，可用来先确认
Java 侧接线正确，再切到内网真实模型。以下命令均在 Linux 上执行（与生产环境一致）。

```bash
cd smart-aster/src/main/python/asr
python3 -m venv .venv && . .venv/bin/activate
pip install -r requirements.txt

# 用 mock 后端起服务（无需内网模型）
ASRWS_BACKEND__PROVIDER=mock python -m app --port 8091
```

看到日志 `[asr] 监听 ws://0.0.0.0:8091/api-ws/v1/realtime, 转写后端=mock` 即就绪。
另开一个终端跑协议冒烟测试：

```bash
.venv/bin/python tests/smoke.py
```

末尾出现 `[smoke] ✅ 全部通过` 即说明 `session.created → speech_started →
transcription.completed → session.finished → 连接复用` 全链路符合 Java 侧预期。

也可直接对已运行的实例做验收（含真实模型时）：

```bash
ASR_SMOKE_URL="ws://127.0.0.1:8091/api-ws/v1/realtime?model=test" python tests/smoke.py
```

---

## 5. 生产部署（Linux）：构建镜像 → 内网运行

适配层是**纯 CPU 的独立中间件**，交付形态就是一个 Docker 镜像。**构建与运行完全解耦**：
`Dockerfile` 负责构建镜像，`docker-compose.yml` 只负责编排运行（不含任何构建逻辑）。推荐流程：
**外网/构建机构建镜像 → `docker save` 导出（或推送私有仓库）→ 内网运行机 `docker load`（或 `pull`）
→ `docker compose up -d` 启动**。所有运行期现场参数集中在同目录 `.env`，改配置不动编排文件。
**全程不涉及模型侧**——内网只需已有一个可访问的 Qwen3-ASR HTTP 端点。

### 5.1 前提

- 内网运行机已装 Docker 与 Compose（`docker compose version` 可用即可）；纯 CPU，1~2 核起步。
- 运行机已存在适配层镜像（由 5.2 构建后 `docker load` 导入，或从私有仓库 `docker pull`）。
- 内网 Qwen3-ASR 已部署并暴露 vLLM OpenAI 兼容 HTTP 端点（见[第 6 节](#6-模型侧部署参考qwen3-asr)），
  记下地址（`.env` 里的 `BACKEND_URL`）与模型名（`SERVED_MODEL`）。

> 想确认地址填对，可在能访问它的机器上 `curl <BACKEND_URL>/models`，应能列出 `SERVED_MODEL`。

### 5.2 构建镜像（外网/构建机，一次性）

`docker-compose.yml` 不再构建镜像，须先用 `Dockerfile` 独立构建（构建期参数用 `--build-arg` 传入）：

```bash
cd smart-aster/src/main/python/asr
PIP_INDEX_URL=https://mirrors.corp/pypi/simple docker build \
  --build-arg ASR_VAD=webrtc \
  --build-arg ASR_SOXR=true \
  -t smartcall/qwen3-asr-ws:1.0.0 .

# 导出镜像 → 拷贝到内网运行机（或 docker tag + docker push 到私有仓库）
docker save -o qwen3-asr-ws.tar smartcall/qwen3-asr-ws:1.0.0
```

**构建期参数（`docker build --build-arg`）**：

| 参数 | 默认 | 说明 |
| --- | --- | --- |
| `ASR_VAD` | `webrtc` | 选装的 VAD 实现：`none` / `webrtc`(推荐) / `silero`(含 torch 约 1GB) |
| `ASR_SOXR` | `true` | 是否装 soxr 高质量重采样（8k→16k 送模型，提升转写精度） |
| `PIP_INDEX_URL` | `https://pypi.org/simple` | pip 源；内网可指向私服 |

> `.env` 里的 `VAD_IMPL` / `ENABLE_SOXR` / `PIP_INDEX_URL` 仅作为上面构建命令的取值来源，
> **compose 运行时不消费**；真正注入容器的运行期参数是 `BACKEND_URL` / `SERVED_MODEL` / `HOST_PORT` 等。
>
> **完全离线构建**（构建机也不能联网）：先在别处
> `pip download -r requirements.txt -d ./wheels --python-version 311 --only-binary=:all:`，
> 把 `wheels/` 放进本目录后给 `docker build` 追加 `--build-arg PIP_ARGS="--no-index --find-links /wheels"`。

### 5.3 启动（内网运行机）

```bash
# 若以镜像文件分发：先加载（走私有仓库则改为 docker pull）
docker load -i qwen3-asr-ws.tar

cd smart-aster/src/main/python/asr
cp .env.example .env
vi .env                      # 至少填 BACKEND_URL / SERVED_MODEL
docker compose up -d         # 只编排、不构建；复用上面已加载的镜像
```

### 5.4 快速验证（启动后逐层确认可用）

从「容器起来」到「Java 能调」层层递进，任一步不符即定位到对应层：

**① 容器状态** —— STATUS 应为 `Up ... (healthy)`（镜像内置 HEALTHCHECK，启动约 15s 后转 healthy）：

```bash
docker compose ps
```

**② 日志确认监听** —— 出现监听日志即 WebSocket 服务就绪：

```bash
docker compose logs -f asr
# 期望：[asr] 监听 ws://0.0.0.0:8091/api-ws/v1/realtime, 转写后端=openai_http
# 跟随日志按 Ctrl+C 退出
```

**③ 存活/就绪探针** —— `/healthz` 返回 **200** 表示「适配层存活 **且** 上游 Qwen3-ASR 可达」，
是真实部署最关键的验收（`HOST_PORT` 默认 8091，若 `.env` 改过请用实际端口）：

```bash
curl http://127.0.0.1:8091/          # 始终 200，返回服务信息与生效配置（密钥脱敏）
curl http://127.0.0.1:8091/healthz   # 200=上游可达；503=上游探活失败（查 BACKEND_URL / SERVED_MODEL）
```

**④ 协议时序自检**（可选，无需真实模型）—— 用镜像内置的 mock 后端在**临时容器**里跑一遍完整识别协议，
确认事件时序符合 Java 侧预期（不影响正在运行的服务）：

```bash
docker run --rm --entrypoint python smartcall/qwen3-asr-ws:1.0.0 tests/smoke.py
# 末尾出现 [smoke] ✅ 全部通过 即代表 session.created → speech_started →
# transcription.completed → session.finished → 连接复用 全链路 OK
```

> 也可对**已运行的真机实例**做协议验收：
> `ASR_SMOKE_URL="ws://127.0.0.1:8091/api-ws/v1/realtime?model=test" python tests/smoke.py`
> （需宿主机装 python+websockets）。注意 smoke 上送的是合成正弦音，真实模型对其转写可能为空，
> 此时以 ①②③ 与下面 Java 实测为准。

**⑤ Java 侧联调** —— 把 `ivr.dashscope.websocket-url` 指向 `ws://<适配层IP>:8091/api-ws/v1/realtime`
（详见[第 7 节](#7-java-侧集成零改动)），发起一通测试呼叫；`docker compose logs -f asr`
出现 `speech_started` 与 `transcription.completed` 即端到端接通。

---

## 6. 模型侧部署参考（Qwen3-ASR）

> 本节仅为**参考**，不属于适配层交付内容。适配层只调用内网已部署的端点。

Qwen3-ASR 官方推荐用 **vLLM** 提供 OpenAI 兼容 HTTP 服务（多模态 `/v1/chat/completions` + `audio_url`）：

```bash
# GPU 机器上（需 CUDA + vllm）
vllm serve Qwen/Qwen3-ASR-1.7B --host 0.0.0.0 --port 8000
# 或使用官方封装命令
qwen-asr-serve Qwen/Qwen3-ASR-1.7B --host 0.0.0.0 --port 8000
```

则适配层 `.env` 填：

```dotenv
BACKEND_URL=http://<GPU机器IP>:8000/v1
SERVED_MODEL=Qwen/Qwen3-ASR-1.7B
BACKEND_API_KEY=EMPTY          # 自部署端点通常免校验
AUDIO_INPUT_STYLE=audio_url    # vLLM 官方示例风格（默认）
```

> 若内网推理服务用的是别的音频入参约定（OpenAI 原生 `input_audio` 或百炼兼容的
> `data:;base64,` 前缀），把 `AUDIO_INPUT_STYLE` 改为 `input_audio` / `dashscope` 即可，
> 无需改代码。

---

## 7. Java 侧集成（零改动）

`DashScopeQwenAsrClient` 已内置 `websocketUrl` 覆盖逻辑，只需在配置中心
（`smart-aster` 的 `application.yml` / Nacos）把 WebSocket 地址指向本适配层：

```yaml
ivr:
  dashscope:
    # 指向内网适配层；Java SDK 会自动拼接 ?model=<asr-option.model> 完成握手
    websocket-url: ws://<适配层IP>:8091/api-ws/v1/realtime
    api-key: ${DASHSCOPE_API_KEY:}   # 适配层不校验，可留占位
    asr-option:
      model: qwen3-asr-flash-realtime  # 保持云模型名即可；适配层一律用 SERVED_MODEL 请求上游
      sample-rate: 8000                # ⚠ 必须与适配层 INPUT_SAMPLE_RATE 一致（电话默认 8000）
      max-end-silence: 800             # 对应适配层 VAD 断句静音时长
      language: zh
      enable-turn-detection: true      # 服务端 VAD 断句（适配层据此工作）
      turn-detection-threshold: 0.2
      corpus-text: ""                  # 热词/语境偏置（可选，透传给模型）
```

> **采样率是硬约束**：Java 侧把话机音频原样 Base64 上送，`asr-option.sample-rate`
> 必须与适配层 `INPUT_SAMPLE_RATE` 一致，否则转写会变速/失真。电话 VoIP 场景统一用 8000。
>
> **模型名无需改**：Java 侧 `model` 保持 `qwen3-asr-flash-realtime` 即可，适配层
> 一律用 `.env` 的 `SERVED_MODEL` 请求上游，忽略握手传来的 `?model=`。换上游模型只改
> `.env` 再 `up -d`（纯配置，无需重建镜像、无需改 Java）。

---

## 8. 协议映射（百炼 Omni Realtime ASR）

### 8.1 上行事件（Java → 适配层，由 DashScope SDK 生成）

| 事件 `type` | 关键字段 | 适配层处理 |
| --- | --- | --- |
| `session.update` | `session.{input_sample_rate,language,turn_detection,...}` | 合并会话参数，回 `session.updated` |
| `input_audio_buffer.append` | `audio`(Base64 PCM，兼容 `delta`) | 投喂 VAD；起说回 `speech_started`，断句触发转写 |
| `input_audio_buffer.commit` | — | 手动断句（`enableTurnDetection=false` 时用） |
| `input_audio_buffer.clear` | — | 丢弃当前语音段（打断） |
| `session.finish` | — | 冲刷残句后回 `session.finished`，**连接保持**以待复用 |

### 8.2 下行事件（适配层 → Java，对齐 `OmniRealtimeCallback.onEvent`）

| 事件 `type` | 关键字段 | Java 侧语义 |
| --- | --- | --- |
| `session.created` | `session.id`（**必填，否则 SDK NPE**） | 会话建立 |
| `session.updated` | `session` | 参数已生效 |
| `input_audio_buffer.speech_started` | `item_id`,`audio_start_ms` | 检测到起说（打断触发点） |
| `input_audio_buffer.speech_stopped` | `item_id`,`audio_end_ms` | 检测到停说 |
| `input_audio_buffer.committed` | `item_id` | 语音段已提交 |
| `conversation.item.input_audio_transcription.text` | `text`,`stash` | 中间预览（`stash` 喂 `dataReference` 做打断/关键字检测） |
| `conversation.item.input_audio_transcription.completed` | `transcript`（**Java 判定识别结束的唯一依据**） | 一句话识别完成，写入 MESSAGE、置 COMPLETE、countDown |
| `conversation.item.input_audio_transcription.failed` | `message` | 本句失败，置 ERROR、countDown |
| `error` | `error.{code,message}` | 会话级错误 |
| `session.finished` | — | `endSessionAsync()` 完成，排空 `sessionEndLatch` |

> **连接复用**：`DashScopeQwenAsrClient` 在构造时建立**一次**连接、跨多次 `process()`
> 复用，每轮结束调 `endSessionAsync()` 并等 `session.finished`。因此适配层收到
> `session.finish` 后**不主动关连接**，仅在 Java 侧 `close()`（通话挂机）真正断开
> WebSocket 时由读循环回收——`tests/smoke.py` 专门验证了这一点。

---

## 9. 配置参考（`ASRWS_*` 环境变量）

配置加载优先级：**内置默认值 < `config/asr.yaml` < `ASRWS_*` 环境变量 < 命令行参数**。
环境变量按字段路径映射，双下划线分隔层级。完整项见 `config/asr.yaml` 与 `.env.example`，
常用项：

| 环境变量 | 默认 | 说明 |
| --- | --- | --- |
| `ASRWS_SERVER__PORT` | `8091` | 监听端口（与 v3ws 的 8090 错开） |
| `ASRWS_SERVER__MAX_SESSIONS` | `64` | 并发会话上限，超限以 1013 拒绝握手 |
| `ASRWS_BACKEND__PROVIDER` | `openai_http` | `openai_http`(生产) / `mock`(联调) |
| `ASRWS_BACKEND__BASE_URL` | `http://127.0.0.1:8000/v1` | 内网 Qwen3-ASR vLLM 端点 |
| `ASRWS_BACKEND__API_KEY` | `EMPTY` | 上游鉴权 key（自部署通常免校验） |
| `ASRWS_BACKEND__AUDIO_INPUT_STYLE` | `audio_url` | `audio_url` / `input_audio` / `dashscope` |
| `ASRWS_BACKEND__STREAM` | `true` | SSE 流式（支撑中间预览）；`false` 一次性拿整句 |
| `ASRWS_MODEL__DEFAULT_MODEL` | `Qwen/Qwen3-ASR-1.7B` | 请求上游用的模型名（= `SERVED_MODEL`） |
| `ASRWS_MODEL__INPUT_SAMPLE_RATE` | `8000` | 上行 PCM 采样率（须与 Java 侧一致） |
| `ASRWS_MODEL__TRANSCRIBE_SAMPLE_RATE` | `16000` | 送模型前重采样到的速率；`0` 表示不重采样 |
| `ASRWS_VAD__PROVIDER` | `auto` | `auto`(silero→webrtc→energy) / 指定其一 |
| `ASRWS_VAD__SILENCE_DURATION_MS` | `800` | 断句静音时长（对应 `maxEndSilence`） |
| `ASRWS_VAD__PARTIAL_ENABLED` | `true` | 是否下发中间预览；GPU 压力大时可关 |
| `ASRWS_ASR__TIMEOUT_MS` | `8000` | 单句转写硬超时，超时下发 `.failed` |

---

## 10. 排障

| 现象 | 排查方向 |
| --- | --- |
| Java 侧握手即断 / 无 `session.created` | 确认 `websocket-url` 端口/路径正确；适配层不校验 Authorization，勿因子协议协商失败——本服务已**不主动选定子协议** |
| 一直等不到 `.completed`、`process()` 超时 | 看日志是否有 `speech_started`：无则是 VAD 没触发（音频太小/采样率不符），有则是上游转写失败（查 `BACKEND_URL` 连通性与 `SERVED_MODEL` 是否匹配） |
| 转写结果变速/失真 | `INPUT_SAMPLE_RATE` 与 Java `asr-option.sample-rate` 不一致 |
| 上游 400 `Invalid value: audio_url` | 内网服务不认 `audio_url`，把 `AUDIO_INPUT_STYLE` 改为 `input_audio` 或 `dashscope` |
| 上游 404 model not found | `SERVED_MODEL` 与 vLLM `serve` 注册名不一致 |
| `curl /healthz` 返回 503 | 适配层活着但上游探活失败（`backend_alive=false`），查模型侧 |
| 中文日志乱码 | 容器已设 `LANG=C.UTF-8`；裸机跑请确认终端为 UTF-8 |

存活/就绪探针：

```bash
curl http://<IP>:8091/          # 始终 200，返回服务信息与生效配置（密钥脱敏）
curl http://<IP>:8091/healthz   # 200=上游可用；503=上游探活失败（附带并发/后端统计）
```
