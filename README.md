<p align="center">
  <img src="docs/images/logo.png" alt="SmartCall Logo" width="200" />
</p>

<h1 align="center">SmartCall · 开源 AI 客服呼叫中心系统</h1>

<p align="center">
  <strong>基于 Java 21 + Spring Boot 3 + Asterisk + LiveKit 的一键部署开源 AI 呼叫中心系统，也可作为语音通话框架嵌入已有应用</strong>
</p>

<p align="center">
  SIP 电话接入、ASR / LLM / TTS 实时对话、呼入外呼、转人工、记录接口与私有化部署。
</p>

<p align="center">
  <a href="https://qidiangk.com">官网</a> ·
  <a href="https://smartcall.qidiangk.com">在线演示</a> ·
  <a href="#quickstart">Quickstart</a> ·
  <a href="benchmark/README.md">Benchmark</a> ·
  <a href="https://qidiangk.com/docs">使用文档</a> ·
  <a href="https://gitee.com/gdzWork/SmartCall">Gitee</a> ·
  <a href="https://github.com/g-mr/SmartCall">GitHub</a> ·
  <a href="README.en.md">English</a>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Java-21-blue" alt="Java 21" />
  <img src="https://img.shields.io/badge/Spring%20Boot-3.5.8-6db33f" alt="Spring Boot 3.5.8" />
  <img src="https://img.shields.io/badge/Asterisk-22-orange" alt="Asterisk 22" />
  <img src="https://img.shields.io/badge/LiveKit-Agents-00a6a6" alt="LiveKit Agents" />
  <img src="https://img.shields.io/badge/AI-呼叫中心-4f7cff" alt="AI 呼叫中心" />
  <img src="https://img.shields.io/badge/SIP-接入-2ea44f" alt="SIP 接入" />
  <img src="https://img.shields.io/badge/私有化-部署-6f42c1" alt="私有化部署" />
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-Apache%202.0-blue" alt="Apache 2.0" /></a>
  <img src="https://img.shields.io/badge/Author-mr.g-blue" alt="Author mr.g" />
</p>

---

> **如果 SmartCall 对你有帮助，欢迎点一个 Star ⭐** —— Star 是项目持续维护最直接的鼓励，也能让更多需要 AI 呼叫中心的开发者找到它。
>
> [Gitee](https://gitee.com/gdzWork/SmartCall) · [GitHub](https://github.com/g-mr/SmartCall) · [AtomGit](https://atomgit.com/ding1254646/SmartCall)

## 项目简介

**SmartCall** 是一个 Apache-2.0 开源的 AI 客服呼叫中心系统：Docker Compose 一键拉起 Asterisk、LiveKit、语音 Agent 与呼叫应用全链路，配置就绪即可接听 AI 来电，支持呼入外呼、转人工和对话记录接口。核心同时是一套可嵌入 Spring Boot 的 AI 语音通话框架，仓库包含四部分：语音通话框架 `smart-voice-realtime`、Asterisk 电话集成 `smart-voice-asterisk`、基于 LiveKit Agents 的 Python 语音 Agent，以及开箱即用的呼叫应用 `smart-demo` 与部署脚本。SIP 电话接入、呼叫控制、实时音频和 ASR / LLM / TTS 在同一条工程链路里，适合智能客服、电话咨询、业务回访、通知提醒和私有化部署。

两种用法：作为独立的呼叫中心系统直接部署，配置就绪即可接听来电、发起外呼，通过配置文件和 API 管理线路与会话；或引入 `smart-voice-realtime` 依赖集成到现有单体应用或微服务，复用已有业务系统。电话接入、会话管理和模型交互交给框架，业务侧只需专注话术、工具和服务逻辑。

开源版是可部署即用的呼叫中心系统，采用 headless 形态：不含 Web 管理后台，通过配置文件和 API 管理；商业版在同一内核上增加管理后台、拖拽 IVR 编辑器、批量外呼任务和人工坐席工作台，详见下方[对比表](#开源版与商业版)。

关键词：开源 AI 呼叫中心、AI 呼叫中心系统、AI 客服、AI 语音通话框架、SIP 呼叫中心、Asterisk、LiveKit、Java 21、Spring Boot 3、智能 IVR、AI 外呼、开箱即用、一键部署、私有化部署、Apache-2.0。

## 为什么选择 SmartCall

- **不是只能演示的 Demo**：SIP 接入、实时语音、模型适配、工具调用和转人工在同一条可运行链路里，按文档能跑通一通真实电话。
- **性能有公开基准**：实测首句响应延迟 p50 777ms、p95 883ms，SIP 建立约 10ms，100 通 20cps 压测零失败，脚本公开可复现（[Benchmark](benchmark/README.md)）。
- **能嵌进现有 Spring Boot 项目**：引入 `smart-voice-realtime` 依赖、声明一个会话配置 Bean，就能让已有业务系统拥有 AI 语音通话能力，不必另起一套架构。
- **开箱即用，能直接当呼叫中心系统用**：Docker Compose 一条命令拉起 Asterisk、LiveKit、Redis 和示例应用，测试分机 `1001`、开场白和呼叫链路已预置，填入模型 Key、配好部署机 IP 即可接听来电、发起外呼。
- **电话链路完整**：Asterisk 负责呼叫控制，AudioSocket 承载实时音频，LiveKit 负责 Agent 建房与派发，ASR / LLM / TTS 可跨厂商组合，也支持自定义适配器和 OpenAI 兼容接口。
- **业务能接进来**：工具调用、会话变量、意图拦截、轮次记录和转接接口，把订单、工单、知识库和人工坐席接进同一通电话。
- **数据边界清楚**：支持私有化部署，录音、转写和客户资料保存在自己的服务器或对象存储里。

## 核心能力

- **接入简单**：Spring Boot 自动装配，一个会话配置 Bean 即可接听来电。
- **自然对话**：流式 ASR → LLM → TTS，支持语音打断、误打断恢复与静默引导，可选开启回声消除和 LLM / TTS 预生成。
- **防旁人打断**：可选开启目标说话人提取，通话中自动注册主叫声纹，只响应主叫语音，旁人交谈不触发打断与误识别。
- **按通定制**：每通电话可独立配置模型、音色、提示词和开场语，灵活适配客服、咨询、回访等业务话术。
- **模型灵活**：内置百炼、DeepSeek、阿里云 NLS、豆包 TTS 及 OpenAI 兼容 LLM 等适配，可跨厂商组合，支持自定义适配器和兼容协议的自建模型服务。
- **呼入外呼**：支持来电应答、主动外呼及挂断；可转接队列或指定目标，转接结束后按需恢复 AI 对话。
- **业务可扩展**：通过工具调用与轮次拦截接入订单、工单、知识库等业务接口，让 AI 对话连接实际业务。
- **对话可留档**：提供轮次文本、音频和打断状态的记录接口，按需接入业务存储与后续分析。
- **部署灵活**：提供 Docker Compose 部署脚本，配置就绪后一键启动示例及依赖服务，支持集成到单体、微服务及多实例应用。

## 适用场景

- **智能客服**：呼入接待、业务咨询、订单查询、售后处理、投诉分流。
- **AI 外呼**：回访、通知、预约确认；开源版提供单通外呼 API，批量任务排期在商业版。
- **智能 IVR**：按按键、意图、条件分支和业务接口编排电话流程（拖拽编辑器在商业版）。
- **知识库问答**：把产品资料、售后政策、业务文档接入智能体。
- **人工坐席**：AI 先接待，复杂问题转人工，保留通话记录和录音；坐席工作台在商业版。
- **私有化部署**：金融、政务、医疗、教育、企业服务等对数据边界有要求的场景。

## 在线演示

- 地址：https://smartcall.qidiangk.com
- 登录页已预填演示账号，直接登录即可体验商业版管理后台：智能体、线路、外呼任务、通话记录和坐席配置。
- 开源版部署后通过电话、外呼 API 和会话配置 Bean 交互，不含管理界面。

## 技术栈

- **后端框架**：Java 21、Spring Boot 3、Redis（跨实例路由按需启用）
- **电话与实时音频**：Asterisk、SIP / RTP、AudioSocket、LiveKit、WebSocket
- **AI 链路**：ASR、LLM、TTS、目标说话人提取、回声消除
- **语音 Agent**：Python 3.11+、LiveKit Agents、ONNX 本地推理（VAD、目标说话人提取）
- **部署**：Docker Compose、单体 / 微服务 / 多实例
- **前端**：Vue 3 + Vite + TypeScript
- **持久层**：MyBatis-Flex + MySQL 持久化

## 性能基准

实测数据（2026-12-10，本地 Docker 环境，脚本公开可复现）：

| 指标 | 结果 |
| --- | --- |
| 首句响应延迟（SIP + ASR 收尾 + TTS 首包） | p50 **777ms** / p95 **883ms** |
| SIP 建立延迟（INVITE→200） | 约 **10ms** |
| 并发压测 | 100 通、20 cps、最大并发 30，**零失败** |

真实电话实测 AI 响应约 1 秒。完整报告、复现脚本与适用边界见 [benchmark](benchmark/README.md)；生产线路、RTP 丢包与高并发需单独验证。

## 可视化 IVR 流程编排（商业版）

商业版管理后台内置拖拽式 IVR 编辑器，构建在与开源版相同的呼叫控制与实时会话链路之上，把电话业务串成可维护的流程：

- 画布上拖拽节点、连线，配置条件分支和子流程。
- 支持语音播放、DTMF 收号、ASR 收听、意图识别、智能体对话、HTTP 服务、脚本、变量赋值、短信、转人工和挂断。
- 节点可以调用业务接口、知识库和 AI 智能体，把“查订单、查进度、预约、回访”放进同一通电话。
- 转人工后可按需恢复 AI 对话，保留通话记录和录音。
- 适合客服接待、售后、预约、通知、回访等需要多轮分支的电话流程。

![SmartCall 可视化 IVR 流程编排](docs/images/ivr-flow-editor.webp)

> 拖拽节点、条件分支和子流程，把电话业务串成可维护的流程。

## 系统架构

```mermaid
flowchart TB
    subgraph App["你的 Spring Boot 应用 · 单体 / 微服务"]
        Config["一个会话配置 Bean"] --> SmartCall["SmartCall 框架 · 会话编排与呼叫控制（会话权威）"]
        Business["业务接口 / 工具调用 / 轮次记录"] <--> SmartCall
    end

    Phone["电话 / SIP 分机"] <-->|"SIP / RTP"| Asterisk["Asterisk"]
    Asterisk <-->|"FastAGI / AMI · 呼叫控制 / 转人工"| SmartCall
    SmartCall -.->|"按需启用"| Redis["Redis · 会话目录 / 跨实例路由"]

    subgraph Duplex["JAVA_REALTIME 模式 · 端对端双工（Java 进程内）"]
        JavaMedia["Java 媒体管道 · 重采样 / 打断 / 留档 / 目标说话人提取"]
        RTModel["Realtime 模型 · 端到端听-想-说"]
        JavaMedia <--> RTModel
    end

    subgraph Cascade["PYTHON_AGENT 模式 · 级联 ASR → LLM → TTS"]
        LiveKit["LiveKit Server · 房间 / Agent 派发信令"]
        Agent["Python Agent · LiveKit Agents"]
        Models["ASR / LLM / TTS · 可组合与自定义扩展"]
        LiveKit -->|"派发 / 进房"| Agent
        Agent <--> Models
    end

    Asterisk <-->|"AudioSocket · TCP 8kHz PCM"| JavaMedia
    Asterisk <-->|"AudioSocket · TCP 8kHz PCM"| Agent
    SmartCall --> JavaMedia
    SmartCall -->|"建房 / 派发"| LiveKit
    SmartCall <-->|"WSS 控制通道 · 配置 / 事件 / 工具 / PCM 留档"| Agent
```

SmartCall（Java）在两种执行模式下都是会话权威，负责电话控制与业务编排；每通电话按 `ExecutionMode` 选择其一：

- **PYTHON_AGENT · 级联**：LiveKit 只做建房与 Agent 派发信令、不承载通话音频，Python Agent（基于 LiveKit Agents）运行 ASR → LLM → TTS，与 Java 经单一 WSS 控制通道交换配置 / 事件 / 工具 / PCM 留档。
- **JAVA_REALTIME · 端对端双工**：Java 进程内直接处理媒体并对接端到端 Realtime 模型，不经 Python Agent 与 LiveKit。

两种模式的通话音频都由 Asterisk 经 **AudioSocket（TCP · 8kHz PCM）** 直连执行端（Python Agent 或 Java 媒体管道），不再经过 LiveKit SIP；框架的跨实例路由按需使用 Redis。

<a id="quickstart" name="quickstart"></a>

## Quickstart：从 clone 到第一通电话

> 首次构建需要下载 Maven / Docker 依赖，约 **20-30 分钟**；跑通后重启约 2 分钟。<br>
> 只想先看效果：打开[在线演示](https://smartcall.qidiangk.com)，登录页已预填演示账号。

### 0. 准备

| 依赖 | 要求 |
| --- | --- |
| Java | 21 |
| 构建 | Maven 3.9+ |
| 容器 | Docker + Docker Compose |
| SIP 测试 | 一个 SIP 软电话（如 Zoiper / MicroSIP） |
| 模型 | 可用的 ASR、LLM、TTS 服务与 Key |

### 1. 克隆并配置

```bash
git clone https://gitee.com/gdzWork/SmartCall.git
cd SmartCall
cp script/.env.example script/.env
```

需要改三处：

| 位置 | 改什么 |
| --- | --- |
| [`DemoConfig.java`](smart-demo/src/main/java/com/smart/demo/config/DemoConfig.java) | ASR、LLM、TTS 的 endpoint、model、API Key、音色 |
| [`pjsip.conf`](script/config/asterisk/pjsip.conf) | `external_signaling_address` 和 `external_media_address` 改为软电话可达的机器 IP |
| [`extensions.conf`](script/config/asterisk/extensions.conf) | 全容器部署时，AGI 地址设为 `agi://smart-call:4573/realtime.agi` |

`DemoConfig.java` 里的 `【xxxxxxxxxxxxxxxx】` 是占位符，必须换成真实服务信息；改完要重新构建 `smart-demo` 镜像才会生效。

### 2. 构建镜像

在仓库根目录执行。Java 镜像使用 Jib 构建，Python Agent 使用 Dockerfile 构建；镜像标签与 Compose 配置一致。

```bash
mvn -pl smart-demo -am clean package jib:dockerBuild -DskipTests
docker build -t smart/smart-agent:2.1.0 ./smart-voice-agent
```

### 3. 启动

```bash
cd script
docker compose up -d
docker compose ps
```

`docker compose ps` 里 `smart-call`、`smart-agent`、`asterisk`、`livekit`、`redis` 应为运行状态。

### 4. 打第一通电话

**呼入：**

1. SIP 软电话注册到部署机器的 `5060/UDP`
2. 用户名 `1001`，密码 `1001@123`
3. 启用 `ulaw` / `alaw`
4. 拨打至少两位的数字号码，例如 `1000` 或 `12345`
5. 听到 AI 开场白后，说一句话，确认 AI 能回应

不需要为 `1000` 创建对应分机；示例会把来电交给 AI 会话。

**呼出：**

保持分机 `1001` 已注册且空闲，在部署机器执行：

```bash
curl -X POST http://127.0.0.1:9999/api/calls/outbound \
  -H "Content-Type: application/json" \
  -d '{"number":"1001"}'
```

正常返回 HTTP `202` 和 `callId`；软电话响铃后接听，即可与 AI 对话。跨机请求把 `127.0.0.1` 换成部署机器 IP。

当前 [`OutboundCallController`](smart-demo/src/main/java/com/smart/demo/controller/OutboundCallController.java) 使用 `PJSIP/{number}@1001`，所以上面是回呼测试分机。真实号码外呼时，把末尾 `1001` 换成已配置的 SIP 中继名称，重新构建示例镜像，`number` 传实际被叫号码。

### 5. 看到什么算成功

- [ ] `docker compose ps` 中核心服务都是运行状态
- [ ] 分机 `1001` 注册成功
- [ ] 拨打 `1000` 能听到 AI 开场白
- [ ] 说一句话，AI 能回应
- [ ] `script/logs/aicc/` 有本轮通话日志
- [ ] 外呼接口返回 `202`，软电话能振铃

### 6. 卡住了先查

| 现象 | 先查 |
| --- | --- |
| 分机注册失败 | 5060/UDP 是否放行、用户名密码、`pjsip.conf` |
| 能振铃但没声音 | RTP 端口、`external_media_address`、NAT、`ulaw`/`alaw` |
| AI 不说话 | `DemoConfig` 模型 Key / endpoint、`docker compose logs -f smart-agent` |
| 外呼失败 | 主叫号码、中继名称、线路并发、SIP 响应码 |
| 找不到日志 | `script/logs/aicc/`、`docker compose logs -f smart-agent` |

更多线路、模型和部署配置见[使用文档](https://qidiangk.com/docs)；SIP 排障可先看 [SIP 检查清单](https://qidiangk.com/resources/sip-checklist)。

## 集成到已有项目

运行环境：**Java 21、Spring Boot 3.5.8**。引入依赖、配置服务、声明一个 Bean 即可接入。

**1. 引入依赖**

先在仓库根目录执行 `mvn -pl smart-voice-realtime -am install -DskipTests`，再将依赖加入已有 Spring Boot 项目：

```xml
<dependency>
    <groupId>com.qidiangk.smart</groupId>
    <artifactId>smart-voice-realtime</artifactId>
    <version>2.1.0</version>
</dependency>
```

**2. 准备服务**

集成时可复用上述基础服务，将示例应用替换为自己的应用，电话与 Agent 连接参照[使用文档](https://qidiangk.com/docs)配置。下面使用百炼模型，启动应用前设置 `DASHSCOPE_API_KEY`，使用已开通相应模型权限的北京地域 API Key。

**3. 声明一个 Bean**

服务配置就绪后，将下面的 `VoiceConfiguration` 放入应用扫描的包中。模型、音色和地址已填好，可直接调整提示词和开场语。

<details>
<summary><strong>展开单 Bean 接入示例</strong></summary>

```java
import com.qidiangk.smart.voice.realtime.api.RealtimeSessionConfigProvider;
import com.qidiangk.smart.voice.realtime.model.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration(proxyBeanMethods = false)
public class VoiceConfiguration {

    @Bean
    RealtimeSessionConfigProvider conversationConfig(@Value("${DASHSCOPE_API_KEY}") String apiKey) {
        var auth = new ModelAuthConfig().setApiKey(apiKey);
        var endpoint = "wss://dashscope.aliyuncs.com/api-ws/v1/inference";

        var asr = new BoundModel()
                .setSlot(ModelSlot.ASR).setProvider(ModelProvider.DASHSCOPE)
                .setAdapter(ModelAdapter.FUN_ASR_REALTIME).setModel("paraformer-realtime-8k-v2")
                .setEndpoint(endpoint).setAuthConfig(auth);

        var llm = new BoundModel()
                .setSlot(ModelSlot.LLM).setProvider(ModelProvider.DASHSCOPE)
                .setAdapter(ModelAdapter.CHAT_COMPLETIONS).setModel("qwen-plus")
                .setEndpoint("https://dashscope.aliyuncs.com/compatible-mode/v1")
                .setAuthConfig(auth);

        var tts = new BoundModel()
                .setSlot(ModelSlot.TTS).setProvider(ModelProvider.DASHSCOPE)
                .setAdapter(ModelAdapter.COSYVOICE).setModel("cosyvoice-v3-flash")
                .setEndpoint(endpoint).setVoice("longanyang").setAuthConfig(auth);

        return call -> new RealtimeSessionConfig()
                .setExecutionMode(ExecutionMode.PYTHON_AGENT)
                .setGreeting("您好，我是 SmartCall 语音助手，请问有什么可以帮您？")
                .setInstructions("你是一位电话语音助手，请用简短、自然的中文回答。")
                .setModels(List.of(asr, llm, tts));
    }
}
```

</details>

[`smart-demo`](smart-demo) 提供[会话配置](smart-demo/src/main/java/com/smart/demo/config/DemoConfig.java)和[外呼接口](smart-demo/src/main/java/com/smart/demo/controller/OutboundCallController.java)示例。模型可自由组合并扩展自定义适配器，业务可通过工具调用和拦截器接入；服务配置、使用方式、模型扩展及集群部署详见[使用文档](https://qidiangk.com/docs)。

## 开源版与商业版

| 能力 | 开源版 | 商业标准版 |
| --- | --- | --- |
| 系统形态 | 一键部署的 headless 呼叫中心系统，配置 + API 驱动 | 同一内核加 Web 管理后台与工作台 |
| 电话接入 | SIP / Asterisk，通过配置文件管理线路 | 后台管理 SIP 线路和来电智能体 |
| 智能 IVR | 呼叫控制与实时会话接口，自行编排 | 拖拽流程编辑器、节点编排与子流程 |
| 实时语音 | LiveKit 引擎与示例代码 | 智能体工作台配置模型、音色、开场白 |
| 企业知识 | 提供扩展接口，自行接入知识源 | MaxKB 或自定义 HTTP 知识源 |
| 批量外呼 | 单通外呼 API 示例 | 名单导入、任务排期、并发控制、失败重呼 |
| 人工坐席 | 转接接口与 Asterisk 队列对接 | 坐席组、排队策略、网页接听与外拨 |
| 运营复盘 | 自行接入记录系统 | 通话记录、录音回放、对话文本与看板 |
| 权限体系 | 自行开发 | 租户、组织、用户和角色权限 |
| 交付方式 | Apache-2.0 源码 | 前后端与语音服务源码，永久更新 |

## 常见问题

**Q：SmartCall 是什么？**

SmartCall 是一个 Apache-2.0 开源的 AI 客服呼叫中心系统（Java 21 + Spring Boot 3 + Asterisk + LiveKit）：Docker Compose 一键部署，配置就绪即可接听 AI 来电，支持呼入外呼、转人工和对话记录。核心同时是可嵌入 Spring Boot 的语音通话框架，能作为依赖集成到已有 Java 应用。开源版不含 Web 管理后台；商业版增加管理后台、拖拽 IVR 和批量外呼任务。

**Q：开源版可以商用吗？**

可以。开源版采用 Apache-2.0 许可，允许商用、修改和分发，需遵守许可证并保留版权及许可声明。具体合规要求建议由企业法务按实际使用方式确认。

**Q：SmartCall 是开箱即用的吗？**

基础服务和示例开箱即用：`docker compose up -d` 一键启动全部依赖，测试分机、开场白和呼叫链路已预置。只需填入 ASR / LLM / TTS 的 Key，并把 Asterisk 外部地址改为部署机 IP，首次构建约 20-30 分钟即可打通第一通电话；不想本地部署，可直接登录在线演示体验。

**Q：SmartCall 和 jambonz、pipecat、LiveKit Agents 有什么区别？**

SmartCall 面向 Java / Spring Boot 技术栈，SIP / Asterisk 电话链路完整，内置转人工、工具调用和轮次拦截等业务接口，适合已有 Java 业务系统的团队。jambonz 是 Node.js 的 SIP 应用平台；pipecat 和 LiveKit Agents 是 Python 语音 Agent 框架——SmartCall 的 Agent 层正构建在 LiveKit Agents 之上，在其上补齐了 SIP 电话接入、Java 呼叫控制和业务编排。

**Q：SmartCall 和 FreeAICC、FreeIPCC、easycallcenter365 等国产开源呼叫中心有什么区别？**

主要差异在电话内核与集成形态：FreeIPCC、FreeAICC（脱胎于 FreeIPCC）和 easycallcenter365 基于 FreeSWITCH / OpenSIPS 体系，FreeIPCC / FreeAICC 还覆盖工单、在线客服等多渠道场景；SmartCall 基于 Asterisk + LiveKit，Agent 层构建在 LiveKit Agents 之上，核心同时是可嵌入 Spring Boot 的框架，能作为依赖集成到已有 Java 应用，并公开可复现的 SIP 与首句延迟基准。选型建议按团队技术栈（Asterisk vs FreeSWITCH）、是否需要嵌入式集成和私有化要求评估，各项目都在快速演进，以各自仓库为准。

**Q：跑通第一通电话需要准备什么？**

Java 21、Maven、Docker 和 Docker Compose，加上一套可用的 ASR / LLM / TTS 服务和测试 SIP 软电话。按下方“快速开始”启动示例，用分机 `1001` 拨一个两位以上号码即可进入 AI 对话。

**Q：支持哪些模型和语音服务？**

内置百炼、DeepSeek、阿里云 NLS、豆包 TTS 及 OpenAI 兼容 LLM 等适配，可跨厂商组合；也支持自定义适配器和兼容协议的自建模型服务。

**Q：开源版有管理后台吗？**

开源版是 headless 系统，不含 Web 管理后台：通过配置文件管理线路与会话，通过 API 外呼和转接，部署即可接听来电。商业版提供完整管理后台：智能体工作台、线路管理、批量外呼、通话记录看板和坐席配置，可先通过在线演示体验。

**Q：开源版和商业版怎么选？**

先用开源版验证线路、模型和业务链路；需要完整后台、批量外呼、人工坐席、运营看板和源码更新时，评估商业标准版。两者可以组合，先开源验证，再按业务范围选择商业交付。

**Q：遇到问题在哪里反馈？**

优先在 [Gitee Issues](https://gitee.com/gdzWork/SmartCall/issues) 或 [GitHub Issues](https://github.com/g-mr/SmartCall/issues) 描述版本、环境、复现步骤和日志；也可以发邮件到 [ding931226@yeah.net](mailto:ding931226@yeah.net)。

## 文档与社区

- 官方网站：[qidiangk.com](https://qidiangk.com)
- 使用文档：[qidiangk.com/docs](https://qidiangk.com/docs)
- 源码仓库：[GitHub](https://github.com/g-mr/SmartCall) · [Gitee](https://gitee.com/gdzWork/SmartCall) · [AtomGit](https://gitcode.com/ding1254646/SmartCall)
- 技术文章：[源码解析与实践](https://blog.csdn.net/ding1254646)
- 联系邮箱：[ding931226@yeah.net](mailto:ding931226@yeah.net)

欢迎 Star 支持，或通过 Issue、Pull Request 反馈问题和参与贡献。

## 贡献

欢迎通过 Issue、Pull Request 和文档修订参与共建：

- **反馈问题**：在 Issue 中写清楚版本、运行环境、复现步骤、期望结果和日志；涉及密钥、客户号码和录音的内容请先脱敏。
- **提交代码**：先开 Issue 讨论方案，再提交小步 PR；PR 描述里说明改动目的、影响范围和验证方式。
- **改进文档**：部署步骤缺失、命令过期、错别字都欢迎直接提 PR。
- **不接收**：把商业版源码、客户数据或未授权的第三方代码提交到公开仓库。

提交前建议本地跑一遍 `mvn -pl smart-voice-realtime -am test`，并确认没有把 `script/.env`、日志或密钥文件带进提交。完整流程见 [CONTRIBUTING.md](CONTRIBUTING.md)。

## 捐赠支持

如果 SmartCall 对你有所帮助，欢迎请作者喝一杯咖啡，支持项目的持续维护与改进。感谢你的支持！

<p align="center">
  <a href="docs/images/donate-wechat.jpg">
    <img src="docs/images/donate-wechat.jpg" alt="微信支付捐赠二维码" width="260" />
  </a>
  <br />
  <sub>微信扫码支持 · 点击图片可查看原图</sub>
</p>

## 开源协议

本项目采用 [Apache License 2.0](LICENSE)，允许商业使用，请遵守许可证并保留适用的版权及许可声明。

## SmartCall 商业版

**让 AI 客服从技术验证走向业务应用。** SmartCall 商业版面向需要完整 AI 客服呼叫中心的企业，提供完整后台、智能体、批量外呼、人工坐席、运营报表、源码交付与永久更新。

欢迎前往官网了解产品，体验在线演示，或联系我们咨询商业版采购与业务需求。

**[商业版源码与交付](https://qidiangk.com/pricing) · [开源版与商业版对比](https://qidiangk.com/open-source) · [客户案例](https://qidiangk.com/cases) · [渠道合作](https://qidiangk.com/partners) · [在线体验](https://smartcall.qidiangk.com)**

---

<p align="center">
  <strong>SmartCall — 让 AI 为每一通电话赋能</strong>
</p>
