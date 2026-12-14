<p align="center">
  <img src="docs/images/logo.png" alt="SmartCall" width="108" />
</p>

<h1 align="center">SmartCall · Open-Source AI Call Center System</h1>

**SmartCall is a complete AI call center system you can host on your own infrastructure.** Use it to answer support calls, look up orders, transfer callers to human agents, and make outbound calls for appointment confirmations and follow-ups.

This repository contains **SmartCall Open Source Edition**, licensed under [Apache-2.0](LICENSE). Deploy it with Docker Compose or embed calling in an existing Spring Boot application. You manage the open-source edition through configuration files and APIs. It has no web admin console.

**[Quick start](#quickstart)** · [Drag-and-drop IVR](#ivr-editor) · [Spring Boot integration](#integration) · [Documentation](https://qidiangk.com/docs) · [Website](https://qidiangk.com) · [Live demo](https://smartcall.qidiangk.com) · [Compare editions](#editions) · [中文](README.md)

<p>
  <img src="https://img.shields.io/badge/Java-21-blue" alt="Java 21" />
  <img src="https://img.shields.io/badge/Spring%20Boot-3.5.8-6db33f" alt="Spring Boot 3.5.8" />
  <img src="https://img.shields.io/badge/Asterisk-22-orange" alt="Asterisk 22" />
  <img src="https://img.shields.io/badge/LiveKit-Agents-00a6a6" alt="LiveKit Agents" />
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-Apache%202.0-blue" alt="Open source · Apache 2.0" /></a>
</p>

## What you can build with the open-source edition

For your first two calls, follow the [quick start](#quickstart). Register a SIP softphone as extension `1001`, dial `1000` to talk to the AI, then use the [outbound API](smart-demo/src/main/java/com/smart/demo/controller/OutboundCallController.java) to have it call you back. Neither test requires a public phone number.

- **Customer support.** Asterisk accepts SIP calls. Connect an order system or knowledge base through [tool calls](smart-voice-realtime/src/main/java/com/qidiangk/smart/voice/realtime/api/RealtimeCallExtensions.java). When a customer needs a human agent, use the [transfer API](smart-voice-realtime/src/main/java/com/qidiangk/smart/voice/realtime/api/RealtimeConversations.java) to route the call to an extension or queue.
- **Appointment confirmations and follow-ups.** Your application can place individual calls with a custom greeting, prompt, and voice. Implement [RealtimeCallRecorder](smart-voice-realtime/src/main/java/com/qidiangk/smart/voice/realtime/record/RealtimeCallRecorder.java) to save text, audio, and playback status for each turn in your system.
- **Real-time conversations.** Callers can interrupt the AI. SmartCall supports recovery from false interruptions and prompts after silence. You can also enable echo cancellation, target speaker extraction, and response pre-generation.
- **Model selection.** Combine speech recognition (ASR), language models (LLMs), and speech synthesis (TTS) from different providers, including Model Studio, DeepSeek, Alibaba Cloud NLS, Doubao TTS, and OpenAI-compatible endpoints. See the [example configuration](smart-demo/src/main/java/com/smart/demo/config/DemoConfig.java) to switch models.

<a id="ivr-editor" name="ivr-editor"></a>

## Drag-and-drop IVR flow editor

SmartCall Commercial Edition includes a **visual interactive voice response (IVR) editor**. Drag nodes for intent detection, HTTP requests, and agent transfers onto the canvas. Connect them to define what happens when a caller speaks or presses a key.

[![SmartCall drag-and-drop IVR editor showing intent detection, knowledge base lookup, and hangup branches](docs/images/ivr-flow-editor.webp)](docs/images/ivr-flow-editor.webp)

For example, a support line can route calls based on the caller’s first sentence.

- **“Where is my order?”** Extract the order number from speech or collect it on the keypad. Connect your order API so the AI can look up the shipment and read back its status.
- **“Can I speak to someone?”** Connect this branch directly to a transfer node that sends the caller to the support queue.

If several flows need an order number, turn that step into a **reusable subflow**. In the open-source edition, you can build call flows in code with the call control and session APIs.

[Live demo](https://smartcall.qidiangk.com) · [Full-size flow editor](docs/images/ivr-flow-editor.webp)

<details>
<summary>View call records and transfers</summary>

[![SmartCall Commercial Edition call records and transfers](docs/images/call-records.webp)](docs/images/call-records.webp)

</details>

## Architecture

The repository includes a [Spring Boot calling application](smart-demo), [Asterisk integration](smart-voice-asterisk), [real-time session framework](smart-voice-realtime), [Python voice agent](smart-voice-agent), and [Docker Compose configuration](script/docker-compose.yml).

![SmartCall Open Source Edition architecture](docs/images/architecture.en.png)

The Java 21 and Spring Boot 3.5.8 application handles call control and session management. Deployments with multiple instances can use Redis to route call commands. Asterisk streams audio directly to the selected runtime over AudioSocket (TCP, 8 kHz PCM). Each call selects one `ExecutionMode`.

- **`PYTHON_AGENT` (default in the example)** uses LiveKit for room creation and agent dispatch. The Python agent runs ASR → LLM → TTS with LiveKit Agents and exchanges configuration, events, tool calls, and audio records with Java over WebSocket.
- **`JAVA_REALTIME` (requires a model adapter)** streams audio directly between Java and a real-time speech model. Register a matching [RealtimeModelAdapter](smart-voice-realtime/src/main/java/com/qidiangk/smart/voice/realtime/model/RealtimeModelAdapter.java) to run without the Python agent or LiveKit.

## Performance benchmarks

The December 10, 2026 tests measured SIP signaling, ASR finalization, and the first TTS audio packet separately. These measurements do not establish end-to-end AI response time or concurrent AI call capacity.

| Test | Result |
| --- | --- |
| [SIP signaling](benchmark/README.md) | 100 calls at 20 calls/s, peak concurrency 30, zero failures, about 10 ms from INVITE to 200 OK |
| [ASR finalization](benchmark/ai/README.md) | p50 250 ms, p95 313 ms |
| [First TTS audio packet](benchmark/ai/README.md) | p50 537 ms, p95 602 ms |

<a id="quickstart" name="quickstart"></a>

## Open-source quick start

The **2.1.1** example uses Model Studio for speech recognition and response generation, and Doubao for speech synthesis. Prepare Java 21, Maven 3.9+, Docker, Docker Compose, model credentials, and a SIP softphone to test incoming and outgoing calls. The first build may take 20–30 minutes.

**1. Configure models and connections**

Clone the repository and copy the environment template.

```bash
git clone https://github.com/g-mr/SmartCall.git
cd SmartCall
cp script/.env.example script/.env
```

- Set `DASHSCOPE_HOST`, `DASHSCOPE_API_KEY`, `DOUBAO_APP_ID`, and `DOUBAO_ACCESS_TOKEN` in `script/.env`. The `smart.demo.models` section in [`application.yml`](smart-demo/src/main/resources/application.yml) reads these values. ASR and LLM share the DashScope host (for example, `xxx.cn-beijing.maas.aliyuncs.com`, without a scheme or path) and API key. Model and voice selection stays in [`DemoConfig.java`](smart-demo/src/main/java/com/smart/demo/config/DemoConfig.java).
- Set `external_signaling_address` and `external_media_address` in [`pjsip.conf`](script/config/asterisk/pjsip.conf) to the deployment machine's IP reachable by your softphone.
- For an all-container deployment, set the AGI address in [`extensions.conf`](script/config/asterisk/extensions.conf) to `agi://smart-call:4573/realtime.agi`. Keep the remaining template defaults in `script/.env`. See the [documentation](https://qidiangk.com/docs) for custom settings.

**2. Build the application images**

Run from the repository root. The project's Jib plugin builds the Java image, and the Dockerfile builds the Python Agent image. Image tags match the Compose configuration.

```bash
mvn -pl smart-demo -am clean package jib:dockerBuild -DskipTests
docker build -t docker.qidiangk.com/voice/smart-agent:2.1.1 ./smart-voice-agent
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

<a id="integration" name="integration"></a>

## Integrate into an existing application

Requirements: **Java 21 and Spring Boot 3.5.8**. Add the dependency, configure services, and declare one Bean.

**1. Add the dependency**

Run `mvn -pl smart-voice-realtime -am install -DskipTests` from the repository root, then add the dependency to your Spring Boot project:

```xml
<dependency>
    <groupId>com.qidiangk.smart</groupId>
    <artifactId>smart-voice-realtime</artifactId>
    <version>2.1.1</version>
</dependency>
```

**2. Prepare services**

Reuse the services above and replace the example application with your own. Configure Asterisk and LiveKit as shown in [application.yml](smart-demo/src/main/resources/application.yml), set `smart.realtime.telephone.enabled=true`, and point `realtime.agi` at your application. The example uses Model Studio models. Set `DASHSCOPE_API_KEY` before starting the application, using a Beijing-region key with access to the selected models.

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

<a id="editions" name="editions"></a>

## Open source vs commercial

**SmartCall Open Source Edition** is a good fit if you already have a business application and want to build your own call flows. For example, your scheduling system can call the outbound API the day before an appointment, have the AI confirm the time, and save the customer's response through a tool call.

**SmartCall Commercial Edition** suits teams that need a complete web console. Supervisors can adjust IVR routing, set up agent groups, import follow-up lists, and configure calling hours and retries. After a campaign, they can filter call records by status and replay recordings.

| Need | SmartCall Open Source Edition (this repository) | SmartCall Commercial Edition |
| --- | --- | --- |
| Inbound calls | Configure SIP in Asterisk and select sessions in code | Manage trunks, numbers, and assigned AI agents in the console |
| AI customer service | Set models, voices, prompts, and greetings per call | Configure conversation scripts, knowledge sources, and tools in the agent workspace |
| Enterprise knowledge | Connect your search service through tool calls | Configure MaxKB or a custom HTTP knowledge source |
| Interactive voice response (IVR) | Build flows with call control and session APIs | [Drag-and-drop editor](#ivr-editor) with keypad input, intent routing, HTTP requests, conditions, and subflows |
| Outbound calls | Place one call per API request | Import lists, schedule campaigns, set concurrency limits, and retry failed calls |
| Human agents | Transfer to a destination or Asterisk queue via API | Set up agent groups and queues, answer and dial in a browser |
| Call review | Store turn text and audio through a recording hook | Search call records, replay recordings, and review transcripts and dashboards |
| Team access | Integrate your own identity and permissions system | Manage tenants, organizations, users, and roles |
| Source code | [Apache-2.0](LICENSE) | Frontend, backend, and related voice services with [lifetime source updates](https://qidiangk.com/pricing) |

## FAQ

### Can I use my existing SIP trunk? Do I need a public number for testing?

Asterisk can connect to an existing SIP trunk. The [quick start](#quickstart) uses softphone extension `1001` for inbound and outbound tests without a public number. To call mobile or landline numbers, configure an outbound trunk and update the dial string in the example.

### Where does a self-hosted deployment process audio and text?

You can run the calling services on your own servers. The example sends audio or text to the cloud services it uses for recognition, language processing, and synthesis. To keep data on your network, configure locally accessible model services and local storage for recordings and transcripts.

### Which edition combines AI customer service, human agents, and outbound campaigns?

**SmartCall Commercial Edition** is a complete, self-hosted AI call center system. Teams manage AI reception, IVR routing, human agents, outbound campaigns, and call records in one console. If you already have an agent desktop, the open-source transfer API can route calls to an existing extension or queue.

### Do I need to buy Commercial Edition to use the open-source code in a business?

No. You can use, modify, and distribute the open-source edition under [Apache-2.0](LICENSE). Commercial modules such as the web console, visual IVR editor, and agent desktop have a separate license.

### Where should I report problems?

Open an issue on [Gitee](https://gitee.com/gdzWork/SmartCall/issues) or [GitHub](https://github.com/g-mr/SmartCall/issues) with the version, environment, reproduction steps, and redacted logs, or [email the maintainer](mailto:ding931226@yeah.net).

## SmartCall Commercial Edition source code and partnerships

Explore AI agents, outbound campaigns, and call records in the [commercial demo](https://smartcall.qidiangk.com). For a deployment proposal and quote, share your use case, expected number of agents, peak concurrent calls, and current SIP setup. The purchase agreement specifies the modules, license terms, and update coverage.

[Source delivery and updates](https://qidiangk.com/pricing) · [Request a quote](https://qidiangk.com/consult) · [Customer stories](https://qidiangk.com/cases) · [Channel partners](https://qidiangk.com/partners)

## Documentation and community

- Website: [qidiangk.com](https://qidiangk.com/)
- Documentation: [qidiangk.com/docs](https://qidiangk.com/docs)
- Source: [GitHub](https://github.com/g-mr/SmartCall) · [Gitee](https://gitee.com/gdzWork/SmartCall) · [AtomGit](https://atomgit.com/ding1254646/SmartCall)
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

The open-source code in this repository is licensed under [Apache License 2.0](LICENSE), which permits commercial use. Follow its terms and retain applicable copyright and license notices.
