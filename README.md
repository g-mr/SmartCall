<p align="center">
  <img src="docs/images/logo.png" alt="SmartCall" width="200" />
</p>

<h1 align="center">SmartCall · 开源 AI 呼叫中心系统</h1>

**SmartCall 是一套完整的 AI 呼叫中心系统，支持私有化部署。** 你可以用它搭建客服热线，让 AI 接听来电、查询订单、转接人工，也可以从业务系统发起外呼，完成预约确认和售后回访。

本仓库提供 **SmartCall 开源版**，采用 [Apache-2.0](LICENSE) 许可。你可以用 Docker Compose 独立部署，也可以把通话能力集成到已有 Spring Boot 项目。开源版通过配置文件和 API 管理，不含 Web 管理后台。

**[快速开始](#quickstart)** · [拖拽式智能 IVR](#ivr-editor) · [Spring Boot 集成](#integration) · [使用文档](https://qidiangk.com/docs) · [官网](https://qidiangk.com) · [在线演示](https://smartcall.qidiangk.com) · [版本对比](#editions) · [English](README.en.md)

<p>
  <img src="https://img.shields.io/badge/Java-21-blue" alt="Java 21" />
  <img src="https://img.shields.io/badge/Spring%20Boot-3.5.8-6db33f" alt="Spring Boot 3.5.8" />
  <img src="https://img.shields.io/badge/Asterisk-22-orange" alt="Asterisk 22" />
  <img src="https://img.shields.io/badge/LiveKit-Agents-00a6a6" alt="LiveKit Agents" />
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-Apache%202.0-blue" alt="开源版 Apache 2.0" /></a>
</p>

## 开源版能做什么

按[快速开始](#quickstart)完成部署后，用 SIP 软电话注册分机 `1001`。先拨打 `1000` 与 AI 对话，再调用[外呼 API](smart-demo/src/main/java/com/smart/demo/controller/OutboundCallController.java) 让 AI 回拨。测试这两通电话无需公网号码。

- **客服热线**通过 Asterisk 接入 SIP 来电。AI 可通过[工具调用](smart-voice-realtime/src/main/java/com/qidiangk/smart/voice/realtime/api/RealtimeCallExtensions.java)查询订单系统或知识库。需要人工处理时，调用[转接接口](smart-voice-realtime/src/main/java/com/qidiangk/smart/voice/realtime/api/RealtimeConversations.java)将来电转到分机或队列。
- **预约确认与回访**可由业务系统通过 API 逐通发起。每通电话都可以设置独立的开场白、提示词和音色。实现 [RealtimeCallRecorder](smart-voice-realtime/src/main/java/com/qidiangk/smart/voice/realtime/record/RealtimeCallRecorder.java) 后，可将每轮对话的文本、音频和播放状态保存到自己的系统。
- **实时语音对话**支持语音打断、误打断恢复和静默引导。可按需开启回声消除、目标说话人提取和回复预生成。
- **语音和对话模型**可以跨厂商组合，分别配置语音识别（ASR）、大语言模型（LLM）和语音合成（TTS）。现有适配器支持百炼、DeepSeek、阿里云 NLS、豆包 TTS 和 OpenAI 兼容接口。可参考[示例配置](smart-demo/src/main/java/com/smart/demo/config/DemoConfig.java)更换模型。

<a id="ivr-editor" name="ivr-editor"></a>

## 拖拽式智能 IVR 流程编排

SmartCall 内置**可视化 IVR（交互式语音应答）编辑器**。把“意图判断”“服务调用”“转人工”等节点拖到画布上，用连线设置分支。客户可以直接说出需求，也可以按键选择服务。

[![SmartCall 拖拽式智能 IVR 编辑器，展示意图判断、知识库检索和挂机分支](docs/images/ivr-flow-editor.webp)](docs/images/ivr-flow-editor.webp)

例如，售后热线可以根据客户的第一句话自动分流。

- **“我想查物流。”** 通过语音提取订单号，或让客户按键输入。接入订单系统的 HTTP 接口后，AI 可以查询并播报配送进度。
- **“帮我转人工。”** 将这条分支直接连到“转人工”节点，让来电进入售后坐席队列。

多个流程都需要核对订单号时，可以把这一步做成**可复用的子流程**。开源版可通过呼叫控制和会话 API 自行编排流程。

[在线演示](https://smartcall.qidiangk.com) · [查看流程大图](docs/images/ivr-flow-editor.webp)

<details>
<summary>查看通话记录与转人工状态</summary>

[![SmartCall 商业版通话记录与转人工状态](docs/images/call-records.webp)](docs/images/call-records.webp)

</details>

## 系统架构

本仓库包含 [Spring Boot 呼叫应用](smart-demo)、[Asterisk 电话接入模块](smart-voice-asterisk)、[实时会话框架](smart-voice-realtime)、[Python 语音 Agent](smart-voice-agent) 和 [Docker Compose 部署配置](script/docker-compose.yml)。

![SmartCall 开源版系统架构](docs/images/architecture.png)

呼叫应用基于 Java 21 和 Spring Boot 3.5.8，负责呼叫控制和会话管理。多实例部署时可使用 Redis 路由通话控制指令。Asterisk 通过 AudioSocket（TCP，8 kHz PCM）将音频直接送到执行端，每通电话可通过 `ExecutionMode` 选择处理方式。

- **`PYTHON_AGENT` 是示例默认模式。** LiveKit 负责创建房间和派发任务。Python 语音 Agent 基于 LiveKit Agents 执行 ASR → LLM → TTS，通过 WebSocket 与 Java 交换配置、事件、工具调用和音频记录。
- **`JAVA_REALTIME` 需要模型适配器。** 应用注册对应的 [RealtimeModelAdapter](smart-voice-realtime/src/main/java/com/qidiangk/smart/voice/realtime/model/RealtimeModelAdapter.java) 后，Java 可直接与端到端实时语音模型双向传输音频，无需 Python Agent 和 LiveKit。

## 性能基准

以下为 2026-12-10 的分项测试。SIP 压测只测信令，语音测试分别测量识别收尾和合成首包。结果不能直接用作完整 AI 对话的响应时间或并发容量。

| 测试项目 | 结果 |
| --- | --- |
| [SIP 信令](benchmark/README.md) | 100 通，20 通/秒，最大并发 30，失败 0 通，INVITE 到 200 OK 约 10 ms |
| [ASR 收尾](benchmark/ai/README.md) | p50 250 ms，p95 313 ms |
| [TTS 首包](benchmark/ai/README.md) | p50 537 ms，p95 602 ms |

<a id="quickstart" name="quickstart"></a>

## 开源版快速开始

**2.1.1** 的示例使用百炼做语音识别和对话生成，使用豆包做语音合成。按以下步骤配置模型凭证，即可用 SIP 软电话测试呼入和外呼。首次构建需下载 Maven 和 Docker 依赖，预计 20–30 分钟。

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
| `script/.env`（[模板](script/.env.example)） | 百炼的 `DASHSCOPE_HOST`、`DASHSCOPE_API_KEY` 和火山引擎的 `DOUBAO_APP_ID`、`DOUBAO_ACCESS_TOKEN` |
| [`pjsip.conf`](script/config/asterisk/pjsip.conf) | `external_signaling_address` 和 `external_media_address` 改为软电话可达的机器 IP |
| [`extensions.conf`](script/config/asterisk/extensions.conf) | 全容器部署时，AGI 地址设为 `agi://smart-call:4573/realtime.agi` |

[`application.yml`](smart-demo/src/main/resources/application.yml) 的 `smart.demo.models` 读取上述环境变量。百炼 ASR 和 LLM 共用域名及 API Key，域名只填主机名，例如 `xxx.cn-beijing.maas.aliyuncs.com`。模型和音色仍在 [`DemoConfig.java`](smart-demo/src/main/java/com/smart/demo/config/DemoConfig.java) 中选择。

### 2. 构建镜像

在仓库根目录执行。Java 镜像使用 Jib 构建，Python Agent 使用 Dockerfile 构建；镜像标签与 Compose 配置一致。

```bash
mvn -pl smart-demo -am clean package jib:dockerBuild -DskipTests
docker build -t docker.qidiangk.com/voice/smart-agent:2.1.1 ./smart-voice-agent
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
| AI 不说话 | `script/.env` 中的百炼域名和模型凭证、`docker compose logs -f smart-agent` |
| 外呼失败 | 主叫号码、中继名称、线路并发、SIP 响应码 |
| 找不到日志 | `script/logs/aicc/`、`docker compose logs -f smart-agent` |

更多线路、模型和部署配置见[使用文档](https://qidiangk.com/docs)；SIP 排障可先看 [SIP 检查清单](https://qidiangk.com/resources/sip-checklist)。

<a id="integration" name="integration"></a>

## 集成到已有项目

运行环境：**Java 21、Spring Boot 3.5.8**。引入依赖、配置服务、声明一个 Bean 即可接入。

**1. 引入依赖**

先在仓库根目录执行 `mvn -pl smart-voice-realtime -am install -DskipTests`，再将依赖加入已有 Spring Boot 项目：

```xml
<dependency>
    <groupId>com.qidiangk.smart</groupId>
    <artifactId>smart-voice-realtime</artifactId>
    <version>2.1.1</version>
</dependency>
```

**2. 准备服务**

复用上述基础服务，将示例应用替换为自己的应用。参照 [application.yml](smart-demo/src/main/resources/application.yml) 配置 Asterisk 和 LiveKit，设置 `smart.realtime.telephone.enabled=true` 并将 `realtime.agi` 指向自己的应用。下方示例使用百炼模型，启动前设置已开通相应模型权限的北京地域 `DASHSCOPE_API_KEY`。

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

<a id="editions" name="editions"></a>

## 开源版与商业版

**SmartCall 开源版**适合已有业务后台、希望自行开发电话流程的团队。例如，预约系统可以在预约前一天调用外呼 API，让 AI 与客户确认时间，再通过工具调用将答复写回预约系统。

**SmartCall 商业版**适合需要完整呼叫中心管理后台的企业。客服主管可以在网页上调整 IVR 分流规则、配置坐席组，或导入回访名单、设置外呼时段和失败重呼规则。任务结束后，可以按通话状态筛选记录并回放录音。

| 业务需求 | SmartCall 开源版（本仓库） | SmartCall 商业版 |
| --- | --- | --- |
| 接听来电 | 在 Asterisk 配置 SIP 线路，用代码指定会话 | 在后台管理线路、号码和接听来电的智能体 |
| AI 客服 | 按通话设置模型、音色、提示词和开场白 | 在智能体工作台配置话术、知识库和业务工具 |
| 企业知识库 | 通过工具调用接入自己的检索服务 | 配置 MaxKB 或自定义 HTTP 知识源 |
| 智能 IVR | 用呼叫控制和会话接口编写流程 | [拖拽式流程编辑器](#ivr-editor)，支持按键收号、意图分流、HTTP 调用、条件分支和子流程 |
| 外呼回访 | 调用 API 发起单通外呼 | 导入名单、安排任务、限制并发、失败重呼 |
| 转人工 | 通过接口转接到指定目标或 Asterisk 队列 | 配置坐席组和排队策略，坐席可在网页接听、外拨 |
| 通话复盘 | 通过记录接口获取每轮文本和音频，自行存储 | 查询通话记录、回放录音、查看对话文本和运营看板 |
| 团队管理 | 对接已有用户和权限系统 | 管理租户、组织、用户和角色权限 |
| 源码交付 | [Apache-2.0 开源代码](LICENSE) | 前端、后端及相关语音服务源码，支持[永久版本更新](https://qidiangk.com/pricing) |

## 常见问题

### 能接入现有 SIP 线路吗？测试需要真实号码吗？

可以通过 Asterisk 对接现有 SIP 中继。[快速开始](#quickstart)使用软电话分机 `1001` 测试呼入和回呼，无需公网电话号码。拨打手机或固话需要可用的外线中继，并将示例中的外呼目标改为该中继。

### 私有化部署后，语音和对话数据在哪里处理？

呼叫服务可部署在自己的服务器上。示例使用百炼和豆包的云服务，对应的音频或文本会发送给模型服务商。若要求数据留在内网，需接入内网可用的模型服务，并配置录音和文本存储。

### 需要 AI 客服、人工坐席和批量外呼的企业，适合哪个版本？

**SmartCall 商业版**是一套支持私有化部署的完整 AI 呼叫中心系统。客服团队可以在同一后台管理 AI 接待、IVR 分流、人工坐席、外呼任务和通话记录。如果已有坐席系统，只需 AI 接待并将来电转给现有分机或队列，可以使用开源版的转接接口。

### 是否需要购买商业版才能在企业项目中使用开源版？

不需要。SmartCall 开源版采用 [Apache-2.0](LICENSE) 许可，遵守许可条款即可商用、修改和分发。商业版的管理后台、可视化 IVR 编辑器和坐席工作台等模块单独授权。

### 遇到问题在哪里反馈？

请在 [Gitee Issues](https://gitee.com/gdzWork/SmartCall/issues) 或 [GitHub Issues](https://github.com/g-mr/SmartCall/issues) 提供版本、环境、复现步骤和脱敏日志，也可以[联系维护者](mailto:ding931226@yeah.net)。

## SmartCall 商业版源码与合作

可先在[商业版演示](https://smartcall.qidiangk.com)中体验智能体配置、外呼任务和通话记录。咨询私有化部署或源码授权时，提供业务场景、预计坐席数、峰值并发和现有 SIP 线路情况，便于确认方案与报价。交付模块、授权和更新范围以采购约定为准。

[源码交付与更新权益](https://qidiangk.com/pricing) · [咨询商业版报价](https://qidiangk.com/consult) · [客户案例](https://qidiangk.com/cases) · [渠道合作](https://qidiangk.com/partners)

## 文档与社区

- 官方网站：[qidiangk.com](https://qidiangk.com)
- 使用文档：[qidiangk.com/docs](https://qidiangk.com/docs)
- 源码仓库：[GitHub](https://github.com/g-mr/SmartCall) · [Gitee](https://gitee.com/gdzWork/SmartCall) · [AtomGit](https://atomgit.com/ding1254646/SmartCall)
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

本仓库的开源代码采用 [Apache License 2.0](LICENSE)，允许商业使用，请遵守许可证并保留适用的版权及许可声明。
