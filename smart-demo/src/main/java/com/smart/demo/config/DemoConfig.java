package com.smart.demo.config;

import com.qidiangk.smart.voice.realtime.api.RealtimeSessionConfigProvider;
import com.qidiangk.smart.voice.realtime.model.*;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;
import java.util.Map;

@Configuration(proxyBeanMethods = false)
public class DemoConfig {
    @Bean
    RealtimeSessionConfigProvider conversationConfig() {
        return call -> newConversation();
    }

    public RealtimeSessionConfig newConversation() {
        var asr = new BoundModel()
                .setSlot(ModelSlot.ASR)
                .setProvider(ModelProvider.DASHSCOPE)
                .setAdapter(ModelAdapter.FUN_ASR_REALTIME)
                .setModel("fun-asr-realtime")
                .setEndpoint("wss://ws-4w7oj6fv6rvq6zmm.cn-beijing.maas.aliyuncs.com/api-ws/v1/inference")
                .setAuthType(ModelAuthType.API_KEY)
                .setAuthConfig(new ModelAuthConfig().setApiKey("sk-xxxx"))
                .setParams(Map.of("max_sentence_silence", 250));


        var llm = new BoundModel()
                .setSlot(ModelSlot.LLM)
                .setProvider(ModelProvider.DASHSCOPE)
                .setAdapter(ModelAdapter.GENERATION)
                .setModel("qwen3.8-flash")
                .setEndpoint("https://ws-4w7oj6fv6rvq6zmm.cn-beijing.maas.aliyuncs.com/api/v1/services/aigc/multimodal-generation/generation")
                .setAuthType(ModelAuthType.API_KEY)
                .setAuthConfig(new ModelAuthConfig().setApiKey("sk-xxx"))
                .setParams(Map.of(
                        "enable_thinking", false,
                        "enable_search", false,
                        "temperature", 0.3,
                        "reasoning_effort", "medium"));

        var tts = new BoundModel()
                .setSlot(ModelSlot.TTS)
                .setProvider(ModelProvider.DOUBAO)
                .setAdapter(ModelAdapter.SEED_TTS)
                .setModel("seed-tts-2.0")
                .setEndpoint("wss://openspeech.bytedance.com/api/v3/tts/bidirection")
                .setAuthType(ModelAuthType.DOUBAO_APP)
                .setAuthConfig(new ModelAuthConfig().setAppId("xxx").setAccessToken("i6Smah5A-xxxx"))
                .setVoice("zh_female_vv_uranus_bigtts")
                .setParams(Map.of("speech_rate", 0, "loudness_rate", 0));

        // 电话对话显式启用并行预生成，避免沿用框架保守默认值后逐段等待 ASR、LLM、TTS。
        var runtime = new RealtimeRuntimeConfig()
                .setVad(new RealtimeRuntimeConfig.VadConfig()
                        .setSilenceDurationMs(800L))
                .setEndpointing(new RealtimeRuntimeConfig.EndpointingConfig()
                        .setMode("fixed")
                        .setDetector("multilingual")
                        .setMinDelayMs(200L)
                        .setMaxDelayMs(3000L))
                // 本地软电话外放会把 AI 播报经麦克风送回，需先消除回声再做识别和打断。
                .setAec(new RealtimeRuntimeConfig.AecConfig()
                        .setEnabled(true)
                        .setDelayMs(100L)
                        .setNoiseSuppression(true)
                        .setHighPass(true)
                        .setWarmupMs(0L))
                .setTextProcessing(new RealtimeRuntimeConfig.TextProcessingConfig()
                        .setBackchannelWords(List.of("嗯", "哦")))
                .setPreemptive(new RealtimeRuntimeConfig.PreemptiveConfig()
                        .setEnabled(true)
                        .setPreemptiveTts(true));

        return new RealtimeSessionConfig()
                .setExecutionMode(ExecutionMode.PYTHON_AGENT)
                .setRuntime(runtime)
                .setGreeting("您好，我是智能语音助手，请问有什么可以帮您？")
                .setInstructions("你是一位电话语音助手，请用简短、自然的中文回答。先用一句完整短句直接作答，再按需补充细节。")
                .setModels(List.of(asr, llm, tts));
    }

}
