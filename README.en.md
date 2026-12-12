<p align="center">
  <img src="docs/images/logo.png" alt="SmartCall Logo" width="200" />
</p>

<h1 align="center">SmartCall · Open-Source AI Customer Service Contact Center System</h1>

<p align="center">
  <strong>A one-command-deploy open-source AI contact center system built with Java 21, Spring Boot 3, Asterisk, and LiveKit — also embeddable as a voice calling framework</strong>
</p>

<p align="center">
  SIP telephony, real-time ASR / LLM / TTS conversations, inbound and outbound calls, human transfer, recording hooks, and private deployment.
</p>

<p align="center">
  <a href="https://qidiangk.com">Website</a> ·
  <a href="https://smartcall.qidiangk.com">Live Demo</a> ·
  <a href="#quickstart">Quickstart</a> ·
  <a href="benchmark/README.md">Benchmark</a> ·
  <a href="https://qidiangk.com/docs">Documentation</a> ·
  <a href="https://gitee.com/gdzWork/SmartCall">Gitee</a> ·
  <a href="https://github.com/g-mr/SmartCall">GitHub</a> ·
  <a href="README.md">中文</a>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Java-21-blue" alt="Java 21" />
  <img src="https://img.shields.io/badge/Spring%20Boot-3.5.8-6db33f" alt="Spring Boot 3.5.8" />
  <img src="https://img.shields.io/badge/Asterisk-22-orange" alt="Asterisk 22" />
  <img src="https://img.shields.io/badge/LiveKit-Agents-00a6a6" alt="LiveKit Agents" />
  <img src="https://img.shields.io/badge/AI-Contact%20Center-4f7cff" alt="AI Contact Center" />
  <img src="https://img.shields.io/badge/SIP-Telephony-2ea44f" alt="SIP Telephony" />
  <img src="https://img.shields.io/badge/Private-Deployment-6f42c1" alt="Private Deployment" />
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-Apache%202.0-blue" alt="Apache 2.0" /></a>
  <img src="https://img.shields.io/badge/Author-mr.g-blue" alt="Author mr.g" />
</p>

---

> **If SmartCall helps you, please give it a Star ⭐** — a Star is the most direct encouragement for ongoing maintenance and helps more developers who need an AI contact center find the project.
>
> [Gitee](https://gitee.com/gdzWork/SmartCall) · [GitHub](https://github.com/g-mr/SmartCall) · [AtomGit](https://atomgit.com/ding1254646/SmartCall)

## Introduction

**SmartCall** is an Apache-2.0 open-source AI customer service contact center system: Docker Compose brings up the full chain of Asterisk, LiveKit, the voice Agent, and the calling application with one command, and it answers AI calls once configured, with inbound and outbound calling, human transfer, and conversation recording hooks. The core is also an embeddable AI voice calling framework for Spring Boot. The repository contains four parts: the voice calling framework `smart-voice-realtime`, the Asterisk telephony integration `smart-voice-asterisk`, a Python voice Agent built on LiveKit Agents, and the ready-to-run calling application `smart-demo` with deployment scripts. SIP telephony, call control, real-time audio, and ASR / LLM / TTS live in one engineering stack, fitting customer service, phone inquiries, follow-up calls, notifications, and private deployment.

Two ways to use it: deploy it as a standalone contact center system — answers and dials calls once configured, with trunks and sessions managed through config files and APIs; or add the `smart-voice-realtime` dependency to an existing monolith or microservice and keep your business systems. The framework handles telephony, sessions, and model interaction so you can focus on conversation design, tools, and business logic.

The open-source edition is a deploy-and-use contact center system in headless form: no web admin UI, managed through config files and APIs. The commercial edition adds the admin back office, a drag-and-drop IVR editor, outbound campaign tasks, and human agent workspaces on the same core; see the [comparison table](#open-source-vs-commercial) below.

Keywords: open-source AI contact center, AI contact center system, AI customer service, AI voice calling framework, SIP contact center, Asterisk, LiveKit, Java 21, Spring Boot 3, visual IVR, AI outbound, out-of-the-box, one-command deployment, private deployment, Apache-2.0.

## Why SmartCall

- **Not a demo-only project**: SIP telephony, real-time voice, model adapters, tool calls, and human transfer live in one runnable path, so you can complete a real call by following the docs.
- **Public benchmarks**: measured first-sentence response latency p50 777ms / p95 883ms, SIP setup around 10ms, and a 100-call 20 cps load test with zero failures — scripts are public and reproducible ([Benchmark](benchmark/README.md)).
- **Fits an existing Spring Boot app**: add the `smart-voice-realtime` dependency and declare one session configuration Bean to bring AI voice calling into your business system without rebuilding the architecture.
- **Out-of-the-box standalone contact center**: one Docker Compose command starts Asterisk, LiveKit, Redis, and the example app, with test extension `1001`, a greeting, and the call path preconfigured; fill in your model API keys and set the deployment machine's IP, and it answers and dials calls.
- **Complete telephony path**: Asterisk handles call control, AudioSocket carries real-time audio, LiveKit handles agent room creation and dispatch, and ASR / LLM / TTS can be combined across providers, with custom adapters and OpenAI-compatible endpoints.
- **Business can join the call**: tool calls, session variables, turn interceptors, recording hooks, and transfer APIs connect orders, tickets, knowledge bases, and human seats to the same call.
- **Clear data boundary**: private deployment keeps recordings, transcripts, and customer data on your own servers or object storage.

## Capabilities

- **Simple integration**: Spring Boot auto-configuration and one session configuration Bean for incoming calls.
- **Natural conversations**: Streaming ASR → LLM → TTS, interruptions, false interruption recovery, and idle prompts, with optional echo cancellation and LLM / TTS pre-generation.
- **Bystander protection**: Optional target speaker extraction automatically enrolls the caller's voiceprint during the call and responds only to the caller's voice, so bystander conversations trigger no interruptions or false recognition.
- **Per-call customization**: Configure models, voices, instructions, and greetings independently for each call to suit customer service, inquiries, and follow-ups.
- **Flexible models**: Combine Model Studio, DeepSeek, Alibaba Cloud NLS, Doubao TTS, and OpenAI-compatible LLM adapters across providers; add custom adapters or connect self-hosted services using compatible protocols.
- **Inbound and outbound**: Answer, dial, and hang up calls; transfer to a queue or a specific destination, with optional AI conversation resumption afterward.
- **Business extensions**: Connect orders, tickets, knowledge bases, and other business APIs through tools and turn interceptors so conversations can take action.
- **Conversation records**: Receive turn text, audio, and interruption status through the recording interface for storage and further analysis.
- **Flexible deployment**: Docker Compose scripts start the example and its dependencies with one command after setup; embed the framework in monoliths, microservices, or multiple instances.

![SmartCall call records and outcomes](docs/images/call-records.webp)

> Call records keep call type, number, agent, trunk, status, duration, and hangup side for review and troubleshooting.

## Use cases

- **Customer service**: inbound reception, inquiries, order lookup, after-sales, and complaint routing.
- **AI outbound**: follow-ups, notifications, and appointment confirmation; the open-source edition provides a single-call outbound API, while campaign scheduling is in the commercial edition.
- **Visual IVR**: route calls by keypad, intent, conditions, and business APIs (the drag-and-drop editor is in the commercial edition).
- **Knowledge base QA**: connect product docs, policies, and business documents to agents.
- **Human agents**: AI first, transfer complex calls, and keep recordings and records; agent workspaces are in the commercial edition.
- **Private deployment**: finance, government, healthcare, education, and enterprise scenarios with data-boundary requirements.

## Live demo

- URL: https://smartcall.qidiangk.com
- The login page is prefilled with a demo account; sign in to explore the commercial back office: agents, trunks, outbound tasks, call records, and agent configuration.
- The open-source edition is used through phone calls, the outbound API, and session configuration Beans after deployment, with no admin UI.

## Tech stack

- **Backend framework**: Java 21, Spring Boot 3, Redis (optional, for cross-instance routing)
- **Telephony and realtime audio**: Asterisk, SIP / RTP, AudioSocket, LiveKit, WebSocket
- **AI pipeline**: ASR, LLM, TTS, target speaker extraction, echo cancellation
- **Voice Agent**: Python 3.11+, LiveKit Agents, local ONNX inference (VAD, target speaker extraction)
- **Deployment**: Docker Compose, monolith / microservices / multiple instances
- **Frontend**: Vue 3 + Vite + TypeScript
- **Persistence**：MyBatis-Flex + MySQL 

## Performance benchmarks

Measured results (2026-12-10, local Docker environment, public reproducible scripts):

| Metric | Result |
| --- | --- |
| First-sentence response (SIP + ASR finalize + TTS first packet) | p50 **777ms** / p95 **883ms** |
| SIP setup (INVITE→200) | around **10ms** |
| Load test | 100 calls, 20 cps, max 30 concurrent, **zero failures** |

Real phone tests show AI responses around 1 second. See [benchmark](benchmark/README.md) for the full report, reproduction scripts, and scope; production trunks, RTP loss, and high concurrency need separate validation.

## Visual IVR (commercial edition)

The commercial back office includes a drag-and-drop IVR editor built on the same call control and real-time session path as the open-source edition, keeping phone journeys maintainable:

- Drag nodes, connect edges, and configure conditions and subflows.
- Use playback, DTMF input, ASR, intent recognition, agent dialogue, HTTP calls, scripts, variables, SMS, human transfer, and hangup.
- Call business APIs, knowledge bases, and AI agents so order lookup, progress checks, appointments, and follow-ups live in one call.
- Resume the AI conversation after a human transfer when needed, while keeping records and recordings.
- Fit customer service, after-sales, appointments, notifications, and follow-up journeys with multiple branches.

![SmartCall visual IVR flow editor](docs/images/ivr-flow-editor.webp)

> Drag nodes, conditions, and subflows into a maintainable phone journey.

## Architecture

```mermaid
flowchart TB
    subgraph App["Your Spring Boot application · monolith / microservice"]
        Config["One session configuration Bean"] --> SmartCall["SmartCall framework · session orchestration and call control (session authority)"]
        Business["Business APIs / tools / turn records"] <--> SmartCall
    end

    Phone["Phone / SIP extension"] <-->|"SIP / RTP"| Asterisk["Asterisk"]
    Asterisk <-->|"FastAGI / AMI · call control / transfer"| SmartCall
    SmartCall -.->|"Optional"| Redis["Redis · session directory / cross-instance routing"]

    subgraph Duplex["JAVA_REALTIME mode · end-to-end duplex (in the Java process)"]
        JavaMedia["Java media pipeline · resample / barge-in / archiving / target-speaker extraction"]
        RTModel["Realtime model · end-to-end listen-think-speak"]
        JavaMedia <--> RTModel
    end

    subgraph Cascade["PYTHON_AGENT mode · cascaded ASR → LLM → TTS"]
        LiveKit["LiveKit Server · room / agent dispatch signaling"]
        Agent["Python Agent · LiveKit Agents"]
        Models["ASR / LLM / TTS · combine or extend"]
        LiveKit -->|"Dispatch / join"| Agent
        Agent <--> Models
    end

    Asterisk <-->|"AudioSocket · TCP 8kHz PCM"| JavaMedia
    Asterisk <-->|"AudioSocket · TCP 8kHz PCM"| Agent
    SmartCall --> JavaMedia
    SmartCall -->|"Rooms / dispatch"| LiveKit
    SmartCall <-->|"WSS control · config / events / tools / PCM archive"| Agent
```

SmartCall (Java) is the session authority in both execution modes, handling call control and business orchestration; each call picks one via `ExecutionMode`:

- **PYTHON_AGENT · cascaded**: LiveKit only does room creation and agent dispatch signaling, not call audio. The Python Agent (built on LiveKit Agents) runs ASR → LLM → TTS and exchanges config / events / tools / PCM archives with Java over a single WSS control channel.
- **JAVA_REALTIME · end-to-end duplex**: Java handles media in-process and connects to an end-to-end Realtime model, with no Python Agent or LiveKit.

In both modes, call audio flows directly between Asterisk and the executor (Python Agent or Java media pipeline) over **AudioSocket (TCP · 8kHz PCM)** rather than through LiveKit SIP; Redis is optional for the framework's cross-instance routing.

<a id="quickstart" name="quickstart"></a>

## Quick start

### Start the example with one command

The [`script`](script) directory provides Docker Compose configuration. Prepare **Java 21, Maven, Docker, and Docker Compose**, then follow these steps to build, start, and verify the example.

**1. Configure models and connections**

Copy the environment template from the repository root:

```bash
cp script/.env.example script/.env
```

- Fill in the ASR, LLM, and TTS endpoints and credentials in [`DemoConfig.java`](smart-demo/src/main/java/com/smart/demo/config/DemoConfig.java), using models and voices enabled for your account.
- Set `external_signaling_address` and `external_media_address` in [`pjsip.conf`](script/config/asterisk/pjsip.conf) to the deployment machine's IP reachable by your softphone.
- For an all-container deployment, set the AGI address in [`extensions.conf`](script/config/asterisk/extensions.conf) to `agi://smart-call:4573/realtime.agi`. Keep the template defaults for addresses and credentials in `script/.env`; see the [documentation](https://qidiangk.com/docs) for custom settings.

**2. Build the application images**

Run from the repository root. The project's Jib plugin builds the Java image, and the Dockerfile builds the Python Agent image. Image tags match the Compose configuration.

```bash
mvn -pl smart-demo -am clean package jib:dockerBuild -DskipTests
docker build -t smart/smart-agent:2.1.0 ./smart-voice-agent
```

**3. Start services**

```bash
cd script
docker compose up -d
docker compose ps
```

**4. Verify inbound and outbound calls**

**Inbound**: Register a SIP softphone with the deployment machine on `5060/UDP`, using username `1001`, password `1001@123`, and `ulaw` / `alaw`. Once registered, dial any numeric destination with at least two digits, such as `1000` or `12345`, to start an AI conversation. No matching destination extension needs to be created.

**Outbound**: End the inbound test and keep extension `1001` registered and idle. Request the example outbound endpoint from the deployment machine:

```bash
curl -X POST http://127.0.0.1:9999/api/calls/outbound -H "Content-Type: application/json" -d '{"number":"1001"}'
```

A normal response is HTTP `202`, containing `callId` and `submission`; `ACCEPTED` means the call was submitted. Answer the softphone when it rings to talk to the AI. For remote requests, replace `127.0.0.1` with the deployment machine's IP.

The current [`OutboundCallController`](smart-demo/src/main/java/com/smart/demo/controller/OutboundCallController.java) builds `PJSIP/{number}@1001`, so this request calls back the test extension. To call real external numbers, replace the trailing `1001` with a configured SIP trunk name, rebuild the example image, and pass the destination as `number`.

**Logs**: Read `smart-call` logs in the host's bind-mounted `script/logs/aicc/` directory (container path `/smart/boot/logs/`). For `smart-agent` console logs, run from `script`:

```bash
docker compose logs -f smart-agent
```

See the [documentation](https://qidiangk.com/docs) for further usage and configuration.

### Integrate into an existing application

Requirements: **Java 21 and Spring Boot 3.5.8**. Add the dependency, configure services, and declare one Bean.

**1. Add the dependency**

Run `mvn -pl smart-voice-realtime -am install -DskipTests` from the repository root, then add the dependency to your Spring Boot project:

```xml
<dependency>
    <groupId>com.qidiangk.smart</groupId>
    <artifactId>smart-voice-realtime</artifactId>
    <version>2.1.0</version>
</dependency>
```

**2. Prepare services**

Reuse the infrastructure above, replace the example application with your own, and follow the [documentation](https://qidiangk.com/docs) to configure telephony and Agent connections. The example uses Model Studio models. Set `DASHSCOPE_API_KEY` before starting the application, using a Beijing-region key with access to the selected models.

**3. Declare one Bean**

Once services are configured, place `VoiceConfiguration` inside your application's component scan. Models, voice, and endpoints are configured; adjust the instructions and greeting for your use case.

<details>
<summary><strong>Expand the single-Bean integration example</strong></summary>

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
                .setGreeting("Hello, I am your SmartCall voice assistant. How can I help?")
                .setInstructions("You are a telephone voice assistant. Answer briefly and naturally in Chinese.")
                .setModels(List.of(asr, llm, tts));
    }
}
```

</details>

[`smart-demo`](smart-demo) provides [session configuration](smart-demo/src/main/java/com/smart/demo/config/DemoConfig.java) and [outbound API](smart-demo/src/main/java/com/smart/demo/controller/OutboundCallController.java) examples. Combine models, add custom adapters, and connect business services through tools and interceptors. See the [documentation](https://qidiangk.com/docs) for configuration, usage, model extensions, and cluster deployment.

## Open source vs commercial

| Area | Open source | Commercial Standard |
| --- | --- | --- |
| System form | One-command-deploy headless contact center system, config + API driven | The same core plus a web back office and workspaces |
| Telephony | SIP / Asterisk, trunks managed in config files | Manage SIP trunks and inbound agents in the back office |
| Visual IVR | Call control and real-time session APIs, orchestrate yourself | Drag-and-drop flow editor, nodes, and subflows |
| Real-time voice | LiveKit engine and example code | Configure models, voices, and greetings in the agent workspace |
| Knowledge | Extension hooks, bring your own source | MaxKB or custom HTTP knowledge sources |
| Outbound | Single-call outbound API example | List import, scheduling, concurrency, and failed-call retry |
| Human agents | Transfer API and Asterisk queue integration | Agent groups, queue strategy, browser answering and dialing |
| Operations | Integrate your own record system | Call records, recordings, transcripts, and dashboards |
| Permissions | Build your own | Tenants, organizations, users, and roles |
| Delivery | Apache-2.0 source | Frontend, backend, and voice-service source with permanent updates |

## FAQ

**What is SmartCall?**

SmartCall is an Apache-2.0 open-source AI customer service contact center system (Java 21 + Spring Boot 3 + Asterisk + LiveKit): one-command Docker Compose deployment, answers AI calls once configured, with inbound and outbound calling, human transfer, and conversation records. The core is also an embeddable Spring Boot voice calling framework that integrates into existing Java applications as a dependency. The open-source edition has no web admin UI; the commercial edition adds the back office, drag-and-drop IVR, and outbound campaign tasks.

**Can I use the open-source edition commercially?**

Yes. It is licensed under Apache-2.0, which permits commercial use, modification, and distribution as long as you follow the license and retain copyright and license notices. Ask your legal team to confirm compliance for your specific use.

**Is SmartCall out of the box?**

The infrastructure and example are: `docker compose up -d` starts every dependency with one command, and the test extension, greeting, and call path are preconfigured. Fill in your ASR / LLM / TTS keys and set the Asterisk external addresses to the deployment machine's IP; the first build takes about 20-30 minutes to complete the first call. To skip deployment, sign in to the live demo.

**How does SmartCall compare with jambonz, pipecat, and LiveKit Agents?**

SmartCall targets the Java / Spring Boot stack with a complete SIP / Asterisk telephony path and built-in business APIs for human transfer, tool calls, and turn interception — a fit for teams with existing Java systems. jambonz is a Node.js SIP application platform; pipecat and LiveKit Agents are Python voice agent frameworks — SmartCall's Agent layer is built on LiveKit Agents and adds SIP telephony, Java call control, and business orchestration on top.

**How does SmartCall compare with Chinese open-source contact centers like FreeAICC, FreeIPCC, and easycallcenter365?**

The main differences are the telephony core and the integration form: FreeIPCC, FreeAICC (derived from FreeIPCC), and easycallcenter365 are built on FreeSWITCH / OpenSIPS, and FreeIPCC / FreeAICC also cover multi-channel scenarios such as tickets and online chat. SmartCall is built on Asterisk + LiveKit with its Agent layer on LiveKit Agents; its core is also an embeddable Spring Boot framework that integrates into existing Java applications as a dependency, and it publishes reproducible SIP and first-sentence latency benchmarks. Choose by your team's stack (Asterisk vs FreeSWITCH), embedding needs, and private-deployment requirements; all projects evolve quickly, so refer to their repositories.

**What do I need to complete the first call?**

Java 21, Maven, Docker, and Docker Compose, plus working ASR / LLM / TTS services and a SIP softphone for testing. Start the example with Quick start, register extension `1001`, and dial any number with at least two digits to enter the AI conversation.

**Which models and voice services are supported?**

Built-in adapters cover Model Studio, DeepSeek, Alibaba Cloud NLS, Doubao TTS, and OpenAI-compatible LLMs, and you can combine them across providers. Custom adapters and compatible self-hosted services are also supported.

**Does the open-source edition have an admin UI?**

The open-source edition is a headless system with no web admin UI: manage trunks and sessions through config files, dial and transfer through APIs, and answer calls right after deployment. The commercial edition provides the full back office: agent workspace, trunk management, outbound campaigns, call-record dashboards, and seat configuration — try the live demo first.

**How do I choose between open source and commercial?**

Validate trunks, models, and the business path with the open-source edition first. When you need the full back office, outbound campaigns, human seats, operational dashboards, and source updates, evaluate Commercial Standard. The two can be combined.

**Where should I report problems?**

Open an issue on [Gitee](https://gitee.com/gdzWork/SmartCall/issues) or [GitHub](https://github.com/g-mr/SmartCall/issues) with the version, environment, reproduction steps, and logs, or email [ding931226@yeah.net](mailto:ding931226@yeah.net).

## Documentation and community

- Website: [qidiangk.com](https://qidiangk.com/)
- Documentation: [qidiangk.com/docs](https://qidiangk.com/docs)
- Source: [GitHub](https://github.com/g-mr/SmartCall) · [Gitee](https://gitee.com/gdzWork/SmartCall) · [AtomGit](https://gitcode.com/ding1254646/SmartCall)
- Articles: [Source code and integration practices](https://blog.csdn.net/ding1254646)
- Email: [ding931226@yeah.net](mailto:ding931226@yeah.net)

Stars, issues, and pull requests are welcome.

## Contributing

Issues, pull requests, and documentation fixes are welcome:

- **Report a problem**: include the version, environment, reproduction steps, expected result, and logs. Redact keys, customer numbers, and recordings before posting.
- **Submit code**: open an issue to discuss the approach first, then send small pull requests that explain the purpose, impact, and verification.
- **Improve docs**: missing deployment steps, stale commands, and typos are all worth a pull request.
- **Not accepted**: commercial source code, customer data, or unlicensed third-party code in the public repository.

Before submitting, run `mvn -pl smart-voice-realtime -am test` locally and make sure `script/.env`, logs, and key files are not included.

## Support the project

If SmartCall has been helpful, consider buying the author a coffee to support ongoing maintenance and improvements. Thank you for your support!

<p align="center">
  <a href="docs/images/donate-wechat.jpg">
    <img src="docs/images/donate-wechat.jpg" alt="Donate via WeChat Pay" width="260" />
  </a>
  <br />
  <sub>Scan with WeChat · Click the image to view the original</sub>
</p>

## License

Licensed under [Apache License 2.0](LICENSE), which permits commercial use. Follow its terms and retain applicable copyright and license notices.

## SmartCall Commercial Edition

**Bring AI customer service into your business.** SmartCall Commercial Edition serves businesses seeking a complete AI contact center, with a full back office, agents, outbound campaigns, human seats, operational reports, source delivery, and permanent updates.

Visit the website, try the live demo, or contact us to discuss purchasing the commercial edition and your business needs.

**[Commercial source and delivery](https://qidiangk.com/pricing) · [Open source vs commercial](https://qidiangk.com/open-source) · [Customer stories](https://qidiangk.com/cases) · [Channel partners](https://qidiangk.com/partners) · [Try the live demo](https://smartcall.qidiangk.com)**

---

<p align="center">
  <strong>SmartCall — Empowering every call with AI</strong>
</p>
