<p align="center">
  <img src="docs/images/logo.png" alt="SmartCall Logo" width="200" />
</p>

<h1 align="center">SmartCall · 开源 AI 客服呼叫中心</h1>

<p align="center">
  <strong>基于 Java 21 + Spring Boot 3 + Asterisk + LiveKit 的开源 AI 客服呼叫中心</strong>
</p>

<p align="center">
  支持 SIP 电话接入、ASR / LLM / TTS 实时对话、智能 IVR、批量外呼、知识库、人工坐席与私有化部署。<br />
  引入依赖，声明一个 Bean，即可让你的 Spring Boot 项目拥有 AI 语音通话能力。
</p>

<p align="center">
  <a href="https://qidiangk.com">官网</a> ·
  <a href="https://smartcall.qidiangk.com">在线演示</a> ·
  <a href="https://qidiangk.com/docs">使用文档</a> ·
  <a href="https://gitee.com/gdzWork/SmartCall">Gitee</a> ·
  <a href="https://github.com/g-mr/SmartCall">GitHub</a> ·
  <a href="https://qidiangk.com/pricing">商业版源码</a> ·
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

**SmartCall** 是一个 Apache-2.0 开源的 AI 客服呼叫中心，也是一套可嵌入 Spring Boot 的 AI 语音通话框架。它把 SIP 电话接入、Asterisk 呼叫控制、LiveKit 实时音频、ASR、LLM、TTS、智能 IVR、批量外呼、知识库和人工坐席放在同一条工程链路里，适合智能客服、电话咨询、业务回访、通知提醒和私有化部署。

你可以把它集成到现有单体应用或微服务，沿用自己的业务系统。电话接入、会话管理和模型交互交给框架，业务侧专注于话术、工具和服务逻辑。

关键词：开源 AI 呼叫中心、AI 客服、SIP 呼叫中心、Asterisk、LiveKit、Java 21、Spring Boot 3、智能 IVR、AI 外呼、私有化部署、Apache-2.0。

## 为什么选择 SmartCall

- **不是只能演示的 Demo**：SIP 接入、实时语音、模型适配、工具调用和转人工在同一条可运行链路里，按文档能跑通一通真实电话。
- **能嵌进现有 Spring Boot 项目**：引入 `smart-voice-realtime` 依赖、声明一个会话配置 Bean，就能让已有业务系统拥有 AI 语音通话能力，不必另起一套架构。
- **电话链路完整**：Asterisk 负责呼叫控制，LiveKit 负责实时音频，ASR / LLM / TTS 可跨厂商组合，也支持自定义适配器和 OpenAI 兼容接口。
- **业务能接进来**：工具调用、会话变量、意图拦截、轮次记录和转接接口，把订单、工单、知识库和人工坐席接进同一通电话。
- **数据边界清楚**：支持私有化部署，录音、转写和客户资料保存在自己的服务器或对象存储里。

## 核心能力

- **接入简单**：Spring Boot 自动装配，一个会话配置 Bean 即可接听来电。
- **自然对话**：流式 ASR → LLM → TTS，支持语音打断、误打断恢复与静默引导，可选开启回声消除和 LLM / TTS 预生成。
- **防旁人打断**：可选开启目标说话人提取，通话中自动注册主叫声纹，只响应主叫语音，旁人交谈不触发打断与误识别。
- **智能 IVR**：拖拽式流程编排，支持语音播放、DTMF 收号、ASR、意图识别、条件分支、HTTP 服务、脚本、转人工和子流程，适合把电话流程做成可视化、可维护的业务编排。
- **按通定制**：每通电话可独立配置模型、音色、提示词和开场语，灵活适配客服、咨询、回访等业务话术。
- **模型灵活**：内置百炼、DeepSeek、阿里云 NLS、豆包 TTS 及 OpenAI 兼容 LLM 等适配，可跨厂商组合，支持自定义适配器和兼容协议的自建模型服务。
- **呼入外呼**：支持来电应答、主动外呼及挂断；可转接队列或指定目标，转接结束后按需恢复 AI 对话。
- **业务可扩展**：通过工具调用与轮次拦截接入订单、工单、知识库等业务接口，让 AI 对话连接实际业务。
- **对话可留档**：提供轮次文本、音频和打断状态的记录接口，按需接入业务存储与后续分析。
- **部署灵活**：提供 Docker Compose 部署脚本，配置就绪后一键启动示例及依赖服务，支持集成到单体、微服务及多实例应用。

![SmartCall 通话记录与通话结果](docs/images/call-records.webp)

> 通话记录保留呼叫类型、号码、坐席、线路、状态、时长和挂断方，便于复盘和排障。

## 适用场景

- **智能客服**：呼入接待、业务咨询、订单查询、售后处理、投诉分流。
- **AI 外呼**：回访、通知、预约确认、名单清洗后的批量外呼。
- **智能 IVR**：按按键、意图、条件分支和业务接口编排电话流程。
- **知识库问答**：把产品资料、售后政策、业务文档接入智能体。
- **人工坐席**：AI 先接待，复杂问题转人工，保留通话记录和录音。
- **私有化部署**：金融、政务、医疗、教育、企业服务等对数据边界有要求的场景。

## 在线演示

- 地址：https://smartcall.qidiangk.com
- 登录页已预填演示账号，直接登录即可体验智能体、线路、外呼任务、通话记录和坐席配置。

## 技术栈

- **后端**：Java 21、Spring Boot 3、MyBatis-Flex、MySQL、Redis
- **电话与实时音频**：Asterisk、SIP / RTP、LiveKit、WebSocket
- **AI 链路**：ASR、LLM、TTS、目标说话人提取、回声消除
- **前端**：Vue 3、Vite、TypeScript
- **部署**：Docker Compose、单体 / 微服务

## 可视化 IVR 流程编排

SmartCall 的智能 IVR 不是把话术写死在代码里，而是用拖拽式流程把电话业务串起来：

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
        Config["一个会话配置 Bean"] --> SmartCall["SmartCall · 会话编排与呼叫控制"]
        Business["业务接口 / 工具调用 / 轮次记录"] <--> SmartCall
    end
    Phone["电话 / SIP 分机"] <-->|"SIP / RTP"| Asterisk["Asterisk"]
    Asterisk <-->|"FastAGI / AMI · 呼叫控制"| SmartCall
    Asterisk <-->|"SIP / RTP · 通话音频"| SIP["LiveKit SIP"]
    SIP <--> LiveKit["LiveKit Server"]
    LiveKit <-->|"实时音频"| Agent["Python Agent"]
    SmartCall -->|"建房 / 派发"| LiveKit
    SmartCall <-->|"WebSocket · 配置 / 事件 / 工具"| Agent
    Agent <--> Models["ASR → LLM → TTS · 可组合与自定义扩展"]
    SmartCall -.->|"按需启用"| Redis["Redis · 会话目录 / 跨实例控制"]
```

上图展示内置的 Python Agent 链路：Spring Boot 负责电话控制与业务编排，通话音频经 Asterisk、LiveKit SIP 和 LiveKit 传递给 Agent；框架的跨实例路由按需使用 Redis。

## 快速开始

### 一键启动示例

项目在 [`script`](script) 中提供 Docker Compose 部署编排。准备 **Java 21、Maven、Docker 和 Docker Compose**，按下面步骤构建、启动并验证示例。

**1. 配置模型与连接信息**

在仓库根目录复制环境变量模板：

```bash
cp script/.env.example script/.env
```

- 填写 [`DemoConfig.java`](smart-demo/src/main/java/com/smart/demo/config/DemoConfig.java) 中 ASR、LLM、TTS 的服务地址和认证信息，使用已开通权限的模型与音色。
- 将 [`pjsip.conf`](script/config/asterisk/pjsip.conf) 的 `external_signaling_address` 和 `external_media_address` 改为软电话可达的部署机器 IP。
- 全容器部署时，将 [`extensions.conf`](script/config/asterisk/extensions.conf) 的 AGI 地址设为 `agi://smart-call:4573/realtime.agi`。自定义配置见[使用文档](https://qidiangk.com/docs)。

**2. 构建应用镜像**

在仓库根目录执行。Java 镜像使用项目内置的 Jib 插件构建，Python Agent 使用 Dockerfile 构建；镜像标签与 Compose 配置一致。

```bash
mvn -pl smart-demo -am clean package jib:dockerBuild -DskipTests
docker build -t smart/smart-agent:2.1.0 ./smart-voice-agent
```

**3. 启动服务**

```bash
cd script
docker compose up -d
docker compose ps
```

**4. 验证呼入与呼出**

**呼入**：使用 SIP 软电话注册到部署机器的 `5060/UDP`，用户名 `1001`、密码 `1001@123`，启用 `ulaw` / `alaw` 编码。注册成功后，随意拨打至少两位的数字号码（如 `1000`、`12345`），即可进入 AI 对话，无需创建对应的被叫分机。

**呼出**：结束呼入测试，保持分机 `1001` 已注册且空闲，在部署机器上请求示例外呼接口：

```bash
curl -X POST http://127.0.0.1:9999/api/calls/outbound -H "Content-Type: application/json" -d '{"number":"1001"}'
```

接口正常响应为 HTTP `202`，返回 `callId` 和 `submission`；`ACCEPTED` 表示外呼已提交。软电话响铃后接听，即可与 AI 对话。跨机请求时，将 `127.0.0.1` 改为部署机器 IP。

当前 [`OutboundCallController`](smart-demo/src/main/java/com/smart/demo/controller/OutboundCallController.java) 使用 `PJSIP/{number}@1001`，上述请求用于回呼测试分机。真实号码外呼时，将末尾的 `1001` 改为已配置的 SIP 中继名称，重新构建示例镜像，`number` 传入实际被叫号码。

**查看日志**：`smart-call` 的运行日志在宿主机挂载目录 `script/logs/aicc/` 中查看（容器内 `/smart/boot/logs/`）。`smart-agent` 查看控制台日志，在 `script` 目录执行：

```bash
docker compose logs -f smart-agent
```

更多使用与配置说明见[使用文档](https://qidiangk.com/docs)。

### 集成到已有项目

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

开源版提供可自行扩展的语音链路，适合验证方案、集成和二次开发；商业标准版补齐智能体工作台、批量外呼、人工坐席、运营看板和权限体系，交付前后端与语音服务源码并永久更新；企业授权版包含商业标准版全部能力，增加盖章授权书、多项目授权范围约定和私有化交付协助。

| 能力 | 开源版 | 商业标准版 |
| --- | --- | --- |
| 电话接入 | SIP / Asterisk，通过配置文件管理线路 | 后台管理 SIP 线路和来电智能体 |
| 实时语音 | LiveKit 引擎与示例代码 | 智能体工作台配置模型、音色、开场白 |
| 企业知识 | 提供扩展接口，自行接入知识源 | MaxKB 或自定义 HTTP 知识源 |
| 批量外呼 | 单通外呼 API 示例 | 名单导入、任务排期、并发控制、失败重呼 |
| 人工坐席 | 转接接口与 Asterisk 队列对接 | 坐席组、排队策略、网页接听与外拨 |
| 运营复盘 | 自行接入记录系统 | 通话记录、录音回放、对话文本与看板 |
| 权限体系 | 自行开发 | 租户、组织、用户和角色权限 |
| 交付方式 | Apache-2.0 源码 | 前后端与语音服务源码，永久更新 |

商业版按使用主体、授权范围和交付需求报价，不公开精确报价；具体交付模块与授权范围以采购确认内容为准。企业授权版和渠道合作见[官网渠道合作页](https://qidiangk.com/partners)，商业版能力对照见[官网定价页](https://qidiangk.com/pricing)。

## 常见问题

**Q：开源版可以商用吗？**

可以。开源版采用 Apache-2.0 许可，允许商用、修改和分发，需遵守许可证并保留版权及许可声明。具体合规要求建议由企业法务按实际使用方式确认。

**Q：跑通第一通电话需要准备什么？**

Java 21、Maven、Docker 和 Docker Compose，加上一套可用的 ASR / LLM / TTS 服务和测试 SIP 软电话。按下方“快速开始”启动示例，用分机 `1001` 拨一个两位以上号码即可进入 AI 对话。

**Q：支持哪些模型和语音服务？**

内置百炼、DeepSeek、阿里云 NLS、豆包 TTS 及 OpenAI 兼容 LLM 等适配，可跨厂商组合；也支持自定义适配器和兼容协议的自建模型服务。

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
