# smart-voice-realtime

Spring Boot 实时电话对话框架，Java 21。提供电话接入、会话/媒体编排、Python Agent 控制面、标准转接和可选集群路由。业务只准备会话 DTO 和可选执行扩展。

## 依赖

```xml
<dependency>
    <groupId>com.qidiangk.smart</groupId>
    <artifactId>smart-voice-realtime</artifactId>
    <version>2.0.0</version>
</dependency>
```

框架不依赖 smart-aicc 或 SmartCall 数据库。Redis 为可选依赖；单实例默认使用本地目录与中继。默认电话实现使用 Asterisk，电话服务只在部署了对应 `asterisk.*` 地址/端口时启用。

## 会话 DTO 入口

已有 AGI 业务入口时：

```java
RealtimeSessionConfig config = buildSessionConfig();
conversations.converse(new AsteriskCallConnection(support), config);
```

`converse` 必须在持有电话的 AGI 线程调用，阻塞到对话结束。框架创建媒体/会话、注册归属、处理恢复并释放资源。无需手工创建 Pipeline、Runner、Binder、LiveKitClient 或登记注册表。

`RealtimeSessionConfig` 是逐通纯数据：执行模式、模型、凭证、提示词、音色、开场语、初始变量、工具 schema 和运行选项。框架校验并深拷贝，不写回调用方 DTO。通话 ID、generation、epoch、电话句柄和连接均由内部上下文管理。

通用运行选项可用类型明确的 DTO；历史 `runtimeConfig` Map 仍兼容，明确指定的类型化选项优先：

```java
config.setRuntime(new RealtimeRuntimeConfig()
    .setVad(new RealtimeRuntimeConfig.VadConfig()
        .setThreshold(0.5).setSilenceDurationMs(500L))
    .setEndpointing(new RealtimeRuntimeConfig.EndpointingConfig()
        .setMinDelayMs(200L).setMaxDelayMs(1000L)));
```

框架不默认提供中文业务话术，也不自动转换数字。原呼叫中心的文本处理策略由 smart-aicc 的 Mapper 显式提供。

## 默认电话入口与唯一 Provider

没有现成 AGI 入口的应用，只需提供一个配置 Provider：

```java
@Bean
RealtimeSessionConfigProvider conversationConfig() {
    return call -> buildSessionConfig(call);
}
```

```yaml
asterisk:
  agi:
    port: 4573
    pool-size: 16
    max-pool-size: 64
  ami:
    host: ${ASTERISK_AMI_HOST}
    port: 5038
    username: ${ASTERISK_AMI_USER}
    password: ${ASTERISK_AMI_PASSWORD}
  media:
    stream:
      host: ${APPLICATION_HOST_REACHABLE_FROM_ASTERISK}
      port: 8091
smart:
  realtime:
    telephone:
      enabled: true
```

Asterisk 接听路由交给 `AGI(agi://应用地址:4573/realtime.agi)`。框架默认脚本取 DTO、接听并进入统一对话入口，不查询线路/租户/Agent 等业务表。

启用默认呼入入口时，`RealtimeSessionConfigProvider` 必须恰好一个；多个 Bean 即使有 `@Primary` 也启动报错。直接传 DTO 的应用无需声明空 Provider。这个约束不限制 Java 模型适配器或 Python 模型工厂的数量。

## 两种模型模式

Java 端到端模式通过 `realtime` 槽提供模型凭证。

```java
var model = new BoundModel()
    .setSlot("realtime").setProvider("my-vendor").setModel("my-model")
    .setEndpoint(endpoint)
    .setAuthType("api_key").setAuthConfig(Map.of("api_key", apiKey));
var config = new RealtimeSessionConfig()
    .setExecutionMode(ExecutionMode.JAVA_REALTIME)
    .setModels(List.of(model))
    .setInstructions("业务提示词");
```

Python 模式提供 `asr`、`llm`、`tts` 三个 `BoundModel` DTO（`stt` 槽名兼容映射为 `asr`）：

```java
var config = new RealtimeSessionConfig()
    .setExecutionMode(ExecutionMode.PYTHON_AGENT)
    .setModels(List.of(asrModel, llmModel, ttsModel))
    .setInstructions("业务提示词");
```

`BoundModel` 包含 provider、adapter、model、endpoint、authType/authConfig、params，以及音色/语速/音量等。模型凭证统一放在各槽的 `authConfig`，Python 模式会将其组装为会话快照中的 `auth` 对象。

```yaml
smart:
  realtime:
    asterisk:
      bridge:
        sip-trunk: livekit-trunk
        dial-timeout-seconds: 30
    customize:
      livekit:
        url: ${LIVEKIT_URL}
        api-key: ${LIVEKIT_API_KEY}
        api-secret: ${LIVEKIT_API_SECRET}
        agent-name: smartcall-agent
```

配置 LiveKit URL 即启用远端 Agent；也可用 `smart.realtime.customize.enabled` 显式控制。旧的 `customize.livekit.sip-trunk/dial-timeout-seconds` 作为兼容回退保留，新电话接入配置优先。

部署 smart-voice-agent 时配置 LiveKit 连接和 `CONTROL_WS_URL`。Servlet 项目默认复用 HTTP 容器的 `/ws/realtime`；非 Servlet/WebFlux/非 Web 项目默认使用独立端口 `9011`。可配置：

```yaml
smart:
  realtime:
    customize:
      ws:
        mode: auto       # auto / servlet / embedded
        path: /ws/realtime
        bind-address: 0.0.0.0
        port: 9011       # 独立监听模式
```

生产可沿用 Nginx WSS 入口；Python URL 需对应实际监听方式。框架负责 WS 服务端、令牌、握手/恢复、中继、房间和 Agent 派发；Python 客户端及 ASR/LLM/TTS 执行继续属于 smart-voice-agent。实际通话音频不经过 JVM，轮次 PCM 补传仅用于归档对账。

## 业务扩展与标准转接

静态 `RealtimeTurnInterceptor`、`FunctionCallHandler`、`RealtimeCallRecorder` Bean 自动作为两参数入口的默认扩展。工具声明由框架收集。需要逐通选择时：

```java
var extensions = new RealtimeCallExtensions(interceptors, handlers, recorder);
conversations.converse(call, config, extensions);
```

三参数入口使用本次明确提供的扩展。配置 DTO 不包含处理器、Bean、线程或 AGI 对象。

不提供业务 `RealtimeTransferExecutor` 也能启动基本对话和标准转接。框架默认提供 Queue/Dial、AMI 状态跟踪、结果判定和 AI 回切：

```java
conversations.transfer(tenant, sessionId, new TransferRequest("sales", 30));
conversations.transfer(tenant, sessionId, TransferRequest.toDial("PJSIP/1001", 30, true));
conversations.hangup(tenant, sessionId);
```

控制请求的接受与完成状态有区别，超时不表示动作未执行。需要保存命令、重试或查询时可使用框架 `RealtimeCommandRouter` 的命令信封接口；业务 HTTP 入口负责授权。

特殊转接可提供自己的 `RealtimeTransferExecutor`，并委托始终可注入的 `AsteriskTransferOperations`。原 smart-aicc 的执行器仅包装业务录音和消息保存，不重复实现 Queue/Dial。

## 基础外呼

```java
OutboundCallReference call = conversations.dial(new DialRequest("PJSIP/号码@中继"), config);
```

需配置 `smart.realtime.telephone.advertised-agi-url=agi://本实例地址:4573/realtime.agi`，回调必须回到发起实例。AMI 通道变量只携带随机关联 ID；模型凭证只保存在有界、自动过期的内存快照。接通后进入同一个 DTO 对话入口，外呼 DTO 路径无需空配置 Provider。

返回 `ACCEPTED` 仅表示 PBX 接受请求，网络超时返回 `UNKNOWN`，框架不自动重拨。接通进入对话后可通过 `hangupByCallId(tenant, call.callId())` 控制。批量外呼、线路选择、重拨和业务留痕由宿主实现。

## Java 模型扩展

固定格式的厂商可以只注册工厂：

```java
@Bean
RealtimeModelAdapter myModel() {
    return RealtimeModelAdapter.of("my-vendor", 16000, 24000, MyModelSession::new);
}
```

`MyModelSession` 实现 `RealtimeModelSession`，构造函数接收配置和 `RealtimeSessionListener`：

- `connect`：建立厂商连接、配置会话、上报就绪。
- `appendAudio`：提交已经按模型输入采样率转换的 s16le PCM；只做厂商编码/消息包装。
- SDK 事件转换为 Listener 的转写、响应、音频、工具、错误/关闭事件。
- `cancelResponse/close`：取消和幂等释放。

朗读、主动开场和 Function Calling 按真实模型能力实现。未实现主动开场仍可等待用户发言。不同模型格式动态变化时，直接实现 `RealtimeModelAdapter` 的采样率方法。框架负责电话侧输入转换、下行播放/归档及通话生命周期；插件不实现 AGI、Redis、LiveKit 或业务数据库访问。smart-aicc 的 DashScope/vLLM 实现保留为具体厂商插件。

## Python 模型扩展

在可信的 worker 启动代码中，先注册工厂，再启动 worker：

```python
from apps.providers import configure_providers

def register_models(registry):
    registry.register("llm", "my-vendor", "my-protocol", MyLLMFactory())

configure_providers(register_models)
# 然后启动原 LiveKit worker；会话 DTO 的 provider/adapter 对应上述注册键。
```

工厂继承 `STTFactory/LLMFactory/TTSFactory`，实现 validate/create，必要时实现可等待的 prewarm。可复用 LiveKit SDK 插件时无需重写流协议。注册完成后冻结；接收通话后禁止更换默认注册表。无需修改 agent.py、Java 框架或内置注册清单。

新认证使用 `authType=custom`，authConfig 结构如下，认证细节由插件校验和执行：

```json
{"scheme":"my-signature","credentials":{"signing_key":"由宿主提供"},"options":{}}
```

Java 透传，Python `CustomAuth.credentials` 使用 SecretStr。现有 none/api_key/阿里云/豆包认证结构继续兼容。OpenAI 协议仍使用 `provider=openai`，扁平 `params={"enable_thinking":false}` 继续有效。

## 可选集群

单实例无须配置 Redis。多实例部署需在宿主增加 `top.jpower:jpower-core-redis:3.0.8`，按该组件配置 `RedisConnectionFactory` 与 `RedissonClient`，并设置：

```yaml
smart:
  realtime:
    routing:
      transport: redis
      cluster-namespace: your-deployment
      asterisk-id: your-pbx
      node-id: ${INSTANCE_ID}  # 每个实例唯一
      signature-secret: ${REALTIME_SHARED_SECRET} # 各节点共享，至少32字符
```

同一集群使用相同 namespace 和签名密钥；asterisk-id 标识共享的电话资源域。目录维护会话归属，routing 将挂断/转接等命令送到持有电话的节点，relay 将 Python 控制文本帧送到该节点。PCM 二进制补传不进入 Redis；WS 接到其他节点时会标记归档缺口，完整通话录音由业务录音扩展保存。需要完整轮次 PCM 时，应将控制连接路由到通话归属节点。

## 验证

使用 Java 21，在 SmartCall 根目录构建基础框架及呼叫中心业务：

```text
mvn -pl smart-aicc -am clean verify
```

真实 SIP、模型服务与电话听感需部署联调。框架职责与独立发布边界见 [架构说明](../docs/architecture.md)。
