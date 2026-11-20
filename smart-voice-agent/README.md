# Smart Voice Agent

Smart Voice 的 Python 语音执行进程，基于 LiveKit Agents 实现 ASR/LLM/TTS 管线、音频处理、轮次门控、模型适配与会话恢复。

会话配置通过 Java 控制端下发，业务工具回到 Java 执行。本模块不直接连接 SmartCall 业务数据库。与 Java 配套的控制通道实现位于 `apps/java_channel.py`，会话契约位于 `apps/session_contract.py`。

Java 将各模型槽的 `authType` 和 `authConfig` 组装为快照中的 `auth` 对象。API Key 认证的格式为 `{"type":"api_key","api_key":"sk-example"}`。

## 组合模式 LLM 配置

在模型目录创建 `type=1` 的模型，使用对应厂商的 API Key，再绑定到 `customize` 智能体的 LLM 槽。Java 根据厂商写入适配器，也会把绑定的扩展参数下发到 `llm.params`。

| 厂商 `provider` | 适配器 `adapter` | 模型与地址示例 |
| --- | --- | --- |
| `dashscope` | `generation` | `qwen-plus` 使用 `https://{WorkspaceId}.cn-beijing.maas.aliyuncs.com/api/v1/services/aigc/text-generation/generation` |
| `dashscope` | `generation` | `qwen3.8-max`、`qwen3.8-flash` 使用 `https://{WorkspaceId}.cn-beijing.maas.aliyuncs.com/api/v1/services/aigc/multimodal-generation/generation` |
| `deepseek` | `responses` | `deepseek-flash`、`deepseek-v4-pro` 使用 `https://api.deepseek.com/responses` |

- **百炼**按 URL 区分原生纯文本与多模态生成接口。将 `{WorkspaceId}` 和地域替换为模型实际开通的业务空间和地域。LLM 槽适用范围是该端点支持、能流式返回文本且支持自定义 Function Calling 的模型。实时音频、图像生成和向量模型使用各自的 API。Qwen 的 `required` 工具策略受模型限制，组合模式当前下发 `auto`。[原生 API](https://help.aliyun.com/zh/model-studio/qwen-api-via-dashscope) · [模型能力表](https://help.aliyun.com/zh/model-studio/text-generation-model)
- **DeepSeek**使用 Responses 流式接口。工具结果和完整对话历史由 Agent 每轮回传。当前只启用非思考模式，因为 Java 会话快照保存的是正文与工具调用记录。可在 `llm.params` 设置 `max_output_tokens` 等模型参数。[DeepSeek Responses 文档](https://api-docs.deepseek.com/zh-cn/guides/responses_api/)
- 已完成 2.0.0 数据库升级且缺少 DeepSeek 厂商项的环境，单独执行 [2.0.0.sql](../../sql/update/2.0.0.sql) 中补齐 `MODEL_PROVIDER/deepseek` 的语句。

## 组合模式通话延迟

音频分帧、打断判定、稳定中间转写触发预生成、流式回复的首尾残片处理和播放授权由 Agent 公共链路处理。LLM 已输出可播报文本或工具调用时，框架会保留现有输出。尚无可用输出的残片回复使用同一个候选预算重试一次。组合模式内置 ASR 的断句静音默认值为 250 ms，模型槽显式配置优先。

`runtime.preemptive.enabled` 启用预生成。开启 `runtime.preemptive.preemptive_tts` 后，支持 `PreparableTTS` 的适配器会并行建立合成会话，取消或超时的候选会释放会话。新增 ASR 适配器通过标准 `INTERIM_TRANSCRIPT` 事件接入预生成，新增 TTS 适配器可通过 `PreparableTTS` 接入会话准备，普通 TTS 继续使用标准合成节点。

## 本地运行

使用 Python 3.11 或 3.12 和 uv，在本目录执行：

```shell
uv sync --frozen
```

复制 `.env.example` 为 `.env`，配置 LiveKit 地址、凭证及 Java 控制通道 `CONTROL_WS_URL`，再执行：

```shell
uv run python -m apps.agent download-files
uv run python -m apps.agent start
```

模型凭证与按通参数由 Java 的会话快照下发；`.env.example` 列出部署配置。Worker 的 `AGENT_NAME` 必须与 Java 配置一致，默认仍为 `smartcall-agent`。

### PyCharm 调试

先在本目录创建并填写 `.env`（仅有 `.env.example` 不会生效）：

- `LIVEKIT_URL`：Python worker 使用 `ws://主机:7880` 或 `wss://域名`；连接 Java 使用的同一台 LiveKit。
- `LIVEKIT_API_KEY` / `LIVEKIT_API_SECRET`：与该 LiveKit 服务端及 Java 端一致。本机 `livekit-server --dev` 使用 `devkey` / `devsecret`；自部署服务使用实际配置的密钥。
- `CONTROL_WS_URL`：Java 控制通道入口，接收通话任务时需要；本机联调可用 `ws://127.0.0.1:9999/ws/realtime`，跨机部署使用 WSS。

添加 Python Run/Debug Configuration：

| 配置项 | 值 |
| --- | --- |
| 运行目标 | Module name：`apps.agent` |
| Parameters | `dev --no-reload` |
| Python interpreter | 本目录 `.venv/bin/python` |
| Working directory | `smart-voice/smart-voice-agent` 的绝对路径 |

先执行一次 `uv run python -m apps.agent download-files` 下载模型，再点击 Debug。
调试配置显式关闭 reload 选项。`.env` 按代码所在项目目录加载，PyCharm 和容器注入的环境变量优先。

`ws_url is required, or set LIVEKIT_URL environment variable` 表示 worker 未取得 LiveKit 地址；
缺少 API key/secret 会报对应配置错误。配置后仍需确保 LiveKit 服务已启动且网络可达。

## Docker

本目录是独立构建上下文：

```shell
docker build -t smartcall-agent:latest .
```

SmartCall 的 `script/livekit/docker-compose.yml` 使用 `smartcall-agent:latest` 镜像。在 SmartCall 根目录执行 `docker build -t smartcall-agent:latest smart-voice/smart-voice-agent` 构建镜像，再在编排目录部署 `agent` 服务；其部署参数由编排目录的 `.env` 注入。

模块不参与 Maven 构建。框架职责与发布边界见 [架构说明](../docs/architecture.md)。
