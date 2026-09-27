# Qwen3-TTS WebSocket 适配层（tts）

把内网**已部署**的开源 [Qwen3-TTS-12Hz-1.7B-CustomVoice](https://modelscope.cn/models/Qwen/Qwen3-TTS-12Hz-1.7B-CustomVoice)
（只提供 HTTP 接口）包装成**阿里云百炼 Qwen-TTS Realtime 语音合成协议的 WebSocket 服务端**，
使 `smart-aster` 的 `DashScopeQwenTtsClient` **零代码改动**即可从公有云百炼切换到内网模型。

> 一句话：**这是一个纯 CPU 的轻量 WS 协议中间件。Java 侧只改一个配置项
> `ivr.dashscope.websocket-url`，其余全部不动；模型侧也无需任何改动——它只要在
> 内网提供一个 OpenAI 兼容的语音合成 HTTP 端点即可。适配层定位可信内网、不做客户端接入鉴权。**

---

## 1. 为什么需要它

开源 Qwen3-TTS 对外提供的是 **HTTP `/v1/audio/speech`（vLLM-Omni Speech API，返回二进制音频）**：
一次请求、一段文本、一整段音频；而 `DashScopeQwenTtsClient` 依赖的是一套**长连接双向事件协议**
（DashScope SDK 的 `QwenTtsRealtime`）：

| Java 侧 `DashScopeQwenTtsClient` 依赖 | 开源 Qwen3-TTS 的 HTTP 接口是否天然具备 |
| --- | --- |
| WebSocket 长连接、`appendText()` + `commit()` 触发合成 | 无（只有一次性 HTTP 请求） |
| `response.audio.delta` 逐帧下发音频（`delta` = Base64 PCM） | 无（REST 一次性返回整段二进制） |
| `response.done` 收尾（Java 据此 countDown `completionLatch`） | 无 |
| `session.update`（音色/采样率/语速/音量）+ `session.created/updated/finished` | 无 |
| 下行采样率 = Java 请求速率（电话 8kHz），且为**裸 PCM**（框架层再封 WAV 头） | 无（模型固定输出 24kHz） |

本适配层在中间补齐这些能力：**WebSocket ⇄ HTTP 协议翻译 + 24kHz→8kHz 重采样 +
整段音频切片流式下发 + 音量增益 + 音色名映射**。它**不部署、不启动、不管理模型**——
只把模型已有的 HTTP 接口"翻译"成 Java 侧期待的双向实时协议。

> ⚠ 与百炼云端 `qwen3-tts-flash-realtime` 的**真·实时流式 WebSocket** 不同：开源
> Qwen3-TTS 的 vLLM-Omni Speech API 目前"**先合成完再整体返回**"（官方 Limitations: No streaming）。
> 本适配层据此把整段音频按 `chunk_ms` 切成多个 `response.audio.delta` 帧连续下发——对电话侧的
> 短播报（IVR 提示、坐席话术）足够实时。若内网端点本身支持 SSE 流式增量，把 `BACKEND_PROVIDER`
> 改为 `sse` 即可边到边下发。对 Java 侧而言，事件契约与百炼完全一致，无需感知底层差异。

---

## 2. 架构与数据流

```
  电话侧                Java 侧（不改）                    本适配层（纯 CPU）           内网 Qwen3-TTS（已部署）
┌─────────┐ 播报文本 ┌────────────────────────┐ WS 长连接 ┌──────────────────┐  HTTP  ┌────────────────────┐
│Asterisk │ <─────── │ DashScopeQwenTtsClient  │ ───────> │ tts (本服务)      │ ─────> │ vLLM-Omni 兼容端点   │
│AudioSock│ 8kHz PCM │  (DashScope QwenTts SDK)│  append  │  · 文本→合成编排   │  二进制 │ /v1/audio/speech    │
│         │  Base64  │  · appendText/commit    │  commit  │  · 24k→8k 重采样   │ <───── │ Qwen3-TTS-CustomVoice│
└─────────┘          │  · onEvent 收 audio.delta│ <─────── │  · 切片/增益/下发  │  音频   └────────────────────┘
                     └────────────────────────┘ 音频事件  └──────────────────┘
```

适配层与模型侧**职责完全解耦**：适配层是纯 CPU 的协议中间件，模型侧只需在内网提供
一个可访问的 HTTP 端点（地址填进 `BACKEND_URL`）。二者可同机也可分机。本 README
**只涉及适配层的部署，不涉及模型侧的任何操作**。

**握手方式**（DashScope Java SDK 的固定行为，适配层完全照做）：

- 地址 = `ivr.dashscope.websocket-url` + `"?model="` + `ivr.dashscope.tts-option.model`
- 请求头 `Authorization: Bearer <api_key>`：Java SDK 总会带上，但**适配层不校验、原样忽略**（可信内网）
- **不协商子协议**（不带 `Sec-WebSocket-Protocol`），否则握手失败

---

## 3. 目录结构

```
tts/
├── app/
│   ├── __init__.py           # 包元信息（__version__）
│   ├── __main__.py           # 进程入口：参数解析、日志、uvicorn 启动
│   ├── config.py             # 配置模型 + YAML/环境变量三级加载（前缀 TTSWS_）
│   ├── audio.py              # PCM 工具：Base64、流式重采样(24k→8k)、WAV 头剥离、增益、切片
│   ├── protocol.py           # 百炼 Qwen-TTS Realtime 事件常量与构造器（严格对齐 Java onEvent）
│   ├── backend.py            # Qwen3-TTS 后端 SPI：openai_speech(REST) / sse(流式) / mock(联调)
│   ├── session.py            # 单连接合成会话编排：文本缓冲 → 合成 → 重采样切片 → audio.delta
│   └── server.py             # Starlette 应用、WS 握手（内网免鉴权）、并发闸门、会话管理
├── config/tts.yaml           # 全量配置（含逐项说明）
├── tests/smoke.py            # mock 后端协议冒烟测试（无需 GPU，CI 可跑）
├── tools/healthcheck.py      # 容器存活探针
├── docker-compose.yml        # 生产运行编排（仅编排、不构建）：参数由 .env 驱动
├── .env.example              # 部署参数模板（复制为 .env 后按现场填写）
├── requirements.txt
├── Dockerfile                # 运行镜像构建（独立 docker build，与 compose 解耦）
└── README.md
```

> 与 ASR 适配层（`../asr`）包结构对称，可对照阅读；差异在于 TTS 无服务端 VAD（无上行音频断句），
> 而多了「24kHz→8kHz 有状态流式重采样」与「整段音频切片下发」。

---

## 4. 快速开始：无模型验证 Java 侧零改动（约 3 分钟）

`mock` 后端不需要模型、不需要 GPU，但**协议时序与真实链路完全一致**（同样走「重采样 →
切片 → Base64 `delta`」全链路），可用来先确认 Java 侧接线正确，再切到内网真实模型。
以下命令均在 Linux 上执行（与生产环境一致）。

```bash
cd smart-aster/src/main/python/tts
python3 -m venv .venv && . .venv/bin/activate
pip install -r requirements.txt

# 用 mock 后端起服务（无需内网模型）
TTSWS_BACKEND__PROVIDER=mock python -m app --port 8092
```

看到日志 `[tts] 监听 ws://0.0.0.0:8092/api-ws/v1/realtime, 合成后端=mock` 即就绪。
另开一个终端跑协议冒烟测试：

```bash
.venv/bin/python tests/smoke.py
```

末尾出现 `[smoke] ✅ 全部通过` 即说明 `session.created → session.updated →
response.audio.delta(裸PCM) → response.done → session.finished → 连接复用` 全链路符合 Java 侧预期。

也可直接对已运行的实例做验收（含真实模型时）：

```bash
TTS_SMOKE_URL="ws://127.0.0.1:8092/api-ws/v1/realtime?model=test" python tests/smoke.py
```

---

## 5. 生产部署（Linux）：构建镜像 → 内网运行

适配层是**纯 CPU 的独立中间件**，交付形态就是一个 Docker 镜像。**构建与运行完全解耦**：
`Dockerfile` 负责构建镜像，`docker-compose.yml` 只负责编排运行（不含任何构建逻辑）。推荐流程：
**外网/构建机构建镜像 → `docker save` 导出（或推送私有仓库）→ 内网运行机 `docker load`（或 `pull`）
→ `docker compose up -d` 启动**。所有运行期现场参数集中在同目录 `.env`，改配置不动编排文件。
**全程不涉及模型侧**——内网只需已有一个可访问的 Qwen3-TTS HTTP 端点。

### 5.1 前提

- 内网运行机已装 Docker 与 Compose（`docker compose version` 可用即可）；纯 CPU，1~2 核起步。
- 运行机已存在适配层镜像（由 5.2 构建后 `docker load` 导入，或从私有仓库 `docker pull`）。
- 内网 Qwen3-TTS 已部署并暴露 vLLM-Omni OpenAI 兼容 HTTP 端点（见[第 6 节](#6-模型侧部署参考qwen3-tts)），
  记下地址（`.env` 里的 `BACKEND_URL`）、模型名（`SERVED_MODEL`）与可用音色（`VOICE`）。

> 想确认地址/音色填对，可在能访问它的机器上 `curl <BACKEND_URL>/audio/voices`，应能列出音色清单。

### 5.2 构建镜像（外网/构建机，一次性）

`docker-compose.yml` 不再构建镜像，须先用 `Dockerfile` 独立构建（构建期参数用 `--build-arg` 传入）：

```bash
cd smart-aster/src/main/python/tts
PIP_INDEX_URL=https://mirrors.corp/pypi/simple docker build \
  --build-arg TTS_SOXR=true \
  -t smartcall/qwen3-tts-ws:1.0.0 .

# 导出镜像 → 拷贝到内网运行机（或 docker tag + docker push 到私有仓库）
docker save -o qwen3-tts-ws.tar smartcall/qwen3-tts-ws:1.0.0
```

**构建期参数（`docker build --build-arg`）**：

| 参数 | 默认 | 说明 |
| --- | --- | --- |
| `TTS_SOXR` | `true` | 是否装 soxr 高质量流式重采样（24k→8k，跨块相位连续、音质最佳）；`false` 回退 numpy 线性插值 |
| `PIP_INDEX_URL` | `https://pypi.org/simple` | pip 源；内网可指向私服 |

> `.env` 里的 `ENABLE_SOXR` / `PIP_INDEX_URL` 仅作为上面构建命令的取值来源，**compose 运行时不消费**；
> 而 `BACKEND_PROVIDER` / `VOICE` / `BACKEND_URL` / `SERVED_MODEL` 等是运行期参数，由 compose 注入容器。
>
> **完全离线构建**（构建机也不能联网）：先在别处
> `pip download -r requirements.txt -d ./wheels --python-version 311 --only-binary=:all:`，
> 把 `wheels/` 放进本目录后给 `docker build` 追加 `--build-arg PIP_ARGS="--no-index --find-links /wheels"`。

### 5.3 启动（内网运行机）

```bash
# 若以镜像文件分发：先加载（走私有仓库则改为 docker pull）
docker load -i qwen3-tts-ws.tar

cd smart-aster/src/main/python/tts
cp .env.example .env
vi .env                      # 至少填 BACKEND_URL / SERVED_MODEL / VOICE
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
docker compose logs -f tts
# 期望：[tts] 监听 ws://0.0.0.0:8092/api-ws/v1/realtime, 合成后端=openai_speech
# 跟随日志按 Ctrl+C 退出
```

**③ 存活/就绪探针** —— `/healthz` 返回 **200** 表示「适配层存活 **且** 上游 Qwen3-TTS 可达」，
是真实部署最关键的验收（`HOST_PORT` 默认 8092，若 `.env` 改过请用实际端口）：

```bash
curl http://127.0.0.1:8092/          # 始终 200，返回服务信息与生效配置（密钥脱敏）
curl http://127.0.0.1:8092/healthz   # 200=上游可达；503=上游探活失败（查 BACKEND_URL / SERVED_MODEL）
```

**④ 协议时序自检**（可选，无需真实模型）—— 用镜像内置的 mock 后端在**临时容器**里跑一遍完整合成协议，
确认事件时序与音频字段符合 Java 侧预期（不影响正在运行的服务）：

```bash
docker run --rm --entrypoint python smartcall/qwen3-tts-ws:1.0.0 tests/smoke.py
# 末尾出现 [smoke] ✅ 全部通过 即代表 session.created → session.updated →
# response.audio.delta(裸PCM,字段名=delta) → response.done → session.finished → 连接复用 全链路 OK
```

> 也可对**已运行的真机实例**做协议验收（真实模型会合成真实音频，比 ASR 更直观）：
> `TTS_SMOKE_URL="ws://127.0.0.1:8092/api-ws/v1/realtime?model=test" python tests/smoke.py`
> （需宿主机装 python+websockets）。

**⑤ Java 侧联调** —— 把 `ivr.dashscope.websocket-url` 指向 `ws://<适配层IP>:8092/api-ws/v1/realtime`
（详见[第 7 节](#7-java-侧集成零改动)），发起一通测试呼叫让其播报一段话术；
`docker compose logs -f tts` 出现 `response.audio.delta` 与 `response.done`、且电话侧听到声音即端到端接通。

---

## 6. 模型侧部署参考（Qwen3-TTS）

> 本节仅为**参考**，不属于适配层交付内容。适配层只调用内网已部署的端点。

Qwen3-TTS 官方推荐用 **vLLM-Omni** 提供 OpenAI 兼容 HTTP 服务（`/v1/audio/speech`）：

```bash
# GPU 机器上（需 CUDA + vllm + vllm-omni）
vllm serve Qwen/Qwen3-TTS-12Hz-1.7B-CustomVoice \
  --stage-configs-path vllm_omni/model_executor/stage_configs/qwen3_tts.yaml \
  --omni --host 0.0.0.0 --port 8000 --trust-remote-code --enforce-eager
```

则适配层 `.env` 填：

```dotenv
BACKEND_URL=http://<GPU机器IP>:8000/v1
SERVED_MODEL=Qwen/Qwen3-TTS-12Hz-1.7B-CustomVoice
BACKEND_API_KEY=EMPTY          # 自部署端点通常免校验
VOICE=Vivian                   # 内置音色名（首字母大写），以 /v1/audio/voices 返回为准
RESPONSE_FORMAT=pcm            # 取裸流，重采样/切片/WAV 封装由适配层与 Java 框架层负责
```

> **音色名差异**：百炼云端 Qwen-TTS 的音色名（如 `Cherry`/`Ethan`）与内网 Qwen3-TTS
> CustomVoice 的音色名（如 `Vivian`/`Ryan`）**不同名**。若 Java 侧配置里用的是百炼音色名，
> 在 `.env` 用 `VOICE_MAP={"Cherry":"Vivian","Ethan":"Ryan"}` 建立映射即可（大小写不敏感），
> 无需改 Java、无需改代码。未配映射时原样透传，为空则回退 `VOICE`。

---

## 7. Java 侧集成（零改动）

`DashScopeQwenTtsClient` 已内置 `websocketUrl` 覆盖逻辑（`Fc.isNotBlank(websocketUrl)` 时用
`paramBuilder.url(...)` 指向自定义端点），只需在配置中心（`smart-aster` 的 `application.yml` / Nacos）
把 WebSocket 地址指向本适配层：

```yaml
ivr:
  dashscope:
    # 指向内网适配层；Java SDK 会自动拼接 ?model=<tts-option.model> 完成握手
    websocket-url: ws://<适配层IP>:8092/api-ws/v1/realtime
    api-key: ${DASHSCOPE_API_KEY:}   # 适配层不校验，可留占位
    tts-option:
      model: qwen3-tts-flash-realtime  # 保持云模型名即可；适配层一律用 SERVED_MODEL 请求上游
      voice: Cherry                    # 百炼音色名；经适配层 VOICE_MAP 映射为内网音色
      sample-rate: 8000                # ⚠ 下行音频采样率，须与适配层 OUTPUT_SAMPLE_RATE 一致
      volume: 50                       # 0~100，50=标准；适配层作为数字增益施加
      speech-rate: 1.0                 # 语速，映射为上游 speed
      pitch-rate: 1.0                  # 语调；上游 REST 无 pitch 参数，默认忽略（仅告警）
```

> **采样率是硬约束**：Java 侧 `tts-option.sample-rate` 决定框架层 `getSampleRate()` 与 WAV 头，
> 必须与适配层 `OUTPUT_SAMPLE_RATE` 一致（电话 VoIP 统一 8000），否则播放变速/失真。
> 适配层会把上游 24kHz 音频重采样到该速率再下发。
>
> **裸 PCM 下发**：适配层始终下发**裸 PCM**（`response.audio.delta` 的 `delta` 字段），
> WAV 容器由 Java 框架层封装——与 `DashScopeQwenTtsClient` 的既有约定一致，避免双重 WAV 头。
>
> **模型名无需改**：Java 侧 `model` 保持 `qwen3-tts-flash-realtime` 即可，适配层一律用
> `.env` 的 `SERVED_MODEL` 请求上游，忽略握手传来的 `?model=`。换上游模型只改 `.env`
> 再 `up -d`（纯配置，无需重建镜像、无需改 Java）。

---

## 8. 协议映射（百炼 Qwen-TTS Realtime）

### 8.1 上行事件（Java → 适配层，由 DashScope SDK 生成）

| 事件 `type` | 关键字段 | 适配层处理 |
| --- | --- | --- |
| `session.update` | `session.{voice,mode,sample_rate/format/response_format,speech_rate,volume,pitch_rate,language}` | 合并会话参数，回 `session.updated` |
| `input_text_buffer.append` | `text`（兼容 `delta`/`input`） | 追加到文本缓冲 |
| `input_text_buffer.commit` | — | 触发一次合成（回 `input_text_buffer.committed`，随后下发 `response.*`） |
| `input_text_buffer.clear` | — | 清空当前文本缓冲（回 `input_text_buffer.cleared`） |
| `session.finish` | — | 排空在途合成后回 `session.finished`，**连接保持**以待复用 |

### 8.2 下行事件（适配层 → Java，对齐 `QwenTtsRealtimeCallback.onEvent`）

| 事件 `type` | 关键字段 | Java 侧语义 |
| --- | --- | --- |
| `session.created` | `session.id`（**必填，否则 SDK NPE**） | 会话建立 |
| `session.updated` | `session` | 参数已生效 |
| `input_text_buffer.committed` | `item_id` | 文本已提交合成 |
| `response.created` | `response.{id,session_id}` | 一次响应开始 |
| `response.output_item.added` / `response.content_part.added` | `response_id`,`item_id` | 输出项/音频内容部分开始 |
| `response.audio.delta` | **`delta`**(Base64 裸 PCM16) | **Java 读 `delta` → Base64 解码 → 写 OutputStream**（首帧 countDown `startLatch`） |
| `response.audio.done` / `response.content_part.done` / `response.output_item.done` | `response_id`,`item_id` | 音频/内容部分/输出项收尾 |
| `response.done` | `response.{id,status,output}` | **合成完成**：closeOutput + `future.complete` + 释放信号量 + countDown `completionLatch`（**有且仅有一次**） |
| `error` | `error.{code,message}` | 本次合成失败，`completeExceptionally` + countDown |
| `session.finished` | — | `finish()` 完成，排空 latch |

> **音频字段名必须是 `delta`**：`DashScopeQwenTtsClient` 硬编码 `getString(message,"delta")`
> 读取音频，写成 `audio`/`data` 都会导致"有声无字/无声"。`tests/smoke.py` 专门断言了这一点。
>
> **连接复用**：`DashScopeQwenTtsClient` 建立**一次**连接、跨多次 `process(say, out)` 复用，
> 每次 `commit()` 后等一个 `response.done`。因此适配层收到 `session.finish` 后**不主动关连接**，
> 仅在 Java 侧 `close()`（先 `finish()` 后 `close()`）真正断开 WebSocket 时由读循环回收。

---

## 9. 配置参考（`TTSWS_*` 环境变量）

配置加载优先级：**内置默认值 < `config/tts.yaml` < `TTSWS_*` 环境变量 < 命令行参数**。
环境变量按字段路径映射，双下划线分隔层级。完整项见 `config/tts.yaml` 与 `.env.example`，
常用项：

| 环境变量 | 默认 | 说明 |
| --- | --- | --- |
| `TTSWS_SERVER__PORT` | `8092` | 监听端口（与 v3ws 8090、asr 8091 错开） |
| `TTSWS_SERVER__MAX_SESSIONS` | `64` | 并发会话上限，超限以 1013 拒绝握手 |
| `TTSWS_BACKEND__PROVIDER` | `openai_speech` | `openai_speech`(REST) / `sse`(流式) / `mock`(联调) |
| `TTSWS_BACKEND__BASE_URL` | `http://127.0.0.1:8000/v1` | 内网 Qwen3-TTS vLLM-Omni 端点 |
| `TTSWS_BACKEND__API_KEY` | `EMPTY` | 上游鉴权 key（自部署通常免校验） |
| `TTSWS_BACKEND__RESPONSE_FORMAT` | `pcm` | 请求上游的音频格式；`pcm` 取裸流（推荐） |
| `TTSWS_BACKEND__MAX_CONCURRENT_REQUESTS` | `16` | 单后端并发合成上限（保护 GPU） |
| `TTSWS_MODEL__DEFAULT_MODEL` | `Qwen/Qwen3-TTS-12Hz-1.7B-CustomVoice` | 请求上游用的模型名（= `SERVED_MODEL`） |
| `TTSWS_MODEL__DEFAULT_VOICE` | `Vivian` | 默认音色（内网 Qwen3-TTS 音色名） |
| `TTSWS_MODEL__VOICE_MAP` | `{}` | 百炼音色名 → 内网音色名的 JSON 映射 |
| `TTSWS_MODEL__OUTPUT_SAMPLE_RATE` | `8000` | 下行采样率（须与 Java 侧一致） |
| `TTSWS_MODEL__MODEL_SAMPLE_RATE` | `24000` | 上游原生采样率（Qwen3-TTS 固定 24k） |
| `TTSWS_TTS__CHUNK_MS` | `100` | 每个 `response.audio.delta` 分片时长(ms) |
| `TTSWS_TTS__TIMEOUT_MS` | `20000` | 单次合成硬超时，超时下发 `error` |

---

## 10. 排障

| 现象 | 排查方向 |
| --- | --- |
| Java 侧握手即断 / 无 `session.created` | 确认 `websocket-url` 端口/路径正确；适配层不校验 Authorization，勿因子协议协商失败——本服务已**不主动选定子协议** |
| 合成有响应但听不到声音 | 检查 `response.audio.delta` 的音频字段名是否为 `delta`（本服务已保证）；Java 侧 `sample-rate` 是否与 `OUTPUT_SAMPLE_RATE` 一致 |
| 播放变速/失真/音调异常 | `OUTPUT_SAMPLE_RATE` 与 Java `tts-option.sample-rate` 不一致；或 `MODEL_SAMPLE_RATE` 与上游实际输出采样率不符（Qwen3-TTS 应为 24000） |
| 播放有"咔哒"杂音/双重头部 | 上游无视 `response_format=pcm` 返回了 WAV——适配层会自动剥离 RIFF 头，若仍有问题确认 `RESPONSE_FORMAT=pcm` |
| `process()` 一直等到超时 | 看日志有无 `response.done`：无则是上游合成失败（查 `BACKEND_URL` 连通性、`SERVED_MODEL` 是否匹配、`error` 事件详情） |
| 音色不对 / 上游报 unknown voice | 用 `curl <BACKEND_URL>/audio/voices` 查内网可用音色，校正 `VOICE` 或 `VOICE_MAP` |
| 上游 404 model not found | `SERVED_MODEL` 与 vLLM-Omni `serve` 注册名不一致 |
| `curl /healthz` 返回 503 | 适配层活着但上游探活失败（`backend_alive=false`），查模型侧 |
| 中文日志乱码 | 容器已设 `LANG=C.UTF-8`；裸机跑请确认终端为 UTF-8 |

存活/就绪探针：

```bash
curl http://<IP>:8092/          # 始终 200，返回服务信息与生效配置（密钥脱敏）
curl http://<IP>:8092/healthz   # 200=上游可用；503=上游探活失败（附带并发/后端统计）
```
