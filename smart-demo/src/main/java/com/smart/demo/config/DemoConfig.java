package com.smart.demo.config;

import com.qidiangk.smart.voice.realtime.api.RealtimeSessionConfigProvider;
import com.qidiangk.smart.voice.realtime.model.*;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;
import java.util.Map;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(DemoModelProperties.class)
@RequiredArgsConstructor
public class DemoConfig {
    private final DemoModelProperties models;

    @Bean
    RealtimeSessionConfigProvider conversationConfig() {
        return call -> newConversation();
    }

    public RealtimeSessionConfig newConversation() {
        var dashscopeHost = models.getDashscope().getHost();

        var asr = newModel(ModelProvider.DASHSCOPE)
                .setSlot(ModelSlot.ASR)
                .setAdapter(ModelAdapter.FUN_ASR_REALTIME)
                .setModel("fun-asr-flash-8k-realtime")
                .setEndpoint("wss://" + dashscopeHost + "/api-ws/v1/inference")
                .setParams(Map.of("max_sentence_silence", 250));

        var llm = newModel(ModelProvider.DASHSCOPE)
                .setSlot(ModelSlot.LLM)
                .setAdapter(ModelAdapter.GENERATION)
                .setModel("qwen3.8-flash")
                .setEndpoint("https://" + dashscopeHost + "/api/v1/services/aigc/multimodal-generation/generation")
                .setParams(Map.of(
                        "enable_thinking", false,
                        "enable_search", false,
                        "temperature", 0.3,
                        "reasoning_effort", "medium"));

        var tts = newModel(ModelProvider.DOUBAO)
                .setSlot(ModelSlot.TTS)
                .setAdapter(ModelAdapter.SEED_TTS)
                .setModel("seed-tts-2.0")
                .setEndpoint("wss://openspeech.bytedance.com/api/v3/tts/bidirection")
                .setVoice("zh_female_vv_uranus_bigtts")
                .setParams(Map.of("speech_rate", 0, "loudness_rate", 0));

        // 电话对话显式启用并行预生成，避免沿用框架保守默认值后逐段等待 ASR、LLM、TTS。
//        var runtime = new RealtimeRuntimeConfig()
//                // 启用说话人门控，避免背景噪声干扰
//                .setSpeakerGate(new RealtimeRuntimeConfig.SpeakerGateConfig()
//                        .setEnabled(true))
//                .setVad(new RealtimeRuntimeConfig.VadConfig()
//                        .setSilenceDurationMs(220L))
//                .setEndpointing(new RealtimeRuntimeConfig.EndpointingConfig()
//                        .setMode("fixed")
//                        .setDetector("vad")
//                        .setMinDelayMs(200L)
//                        .setMaxDelayMs(3000L))
//                // 本地软电话外放会把 AI 播报经麦克风送回，需先消除回声再做识别和打断。
//                .setAec(new RealtimeRuntimeConfig.AecConfig()
//                        // 开启 AEC 回声消除
//                        .setEnabled(true)
//                        .setDelayMs(100L)
//                        .setNoiseSuppression(true)
//                        .setHighPass(true)
//                        .setWarmupMs(0L))
//                .setPreemptive(new RealtimeRuntimeConfig.PreemptiveConfig()
//                        // 开启LLM和TTS预生成
//                        .setEnabled(true)
//                        .setPreemptiveTts(true));

        return new RealtimeSessionConfig()
                .setExecutionMode(ExecutionMode.PYTHON_AGENT)
//                .setRuntimeConfig(runtime)
                .setGreeting("您好，我是智能语音助手，请问有什么可以帮您？")
                .setInstructions("你是一位电话语音助手，请用简短、自然的中文回答。先用一句完整短句直接作答，再按需补充细节。")
                .setModels(List.of(asr, llm, tts));
    }

    /** 每个模型独立装配凭证，避免不同会话或槽位共享可变的认证对象。 */
    private BoundModel newModel(ModelProvider provider) {
        var model = new BoundModel().setProvider(provider);
        var auth = model.getAuthConfig();
        switch (provider) {
            case DASHSCOPE -> auth.setApiKey(models.getDashscope().getApiKey());
            case DEEPSEEK -> auth.setApiKey(models.getDeepseek().getApiKey());
            case OPENAI -> {
                var openai = models.getOpenai();
                model.setEndpoint(openai.getEndpoint());
                auth.setApiKey(openai.getApiKey());
            }
            case DOUBAO -> {
                var doubao = models.getDoubao();
                model.setAuthType(ModelAuthType.DOUBAO_APP);
                auth.setAppId(doubao.getAppId()).setAccessToken(doubao.getAccessToken());
            }
            case ALIYUN -> {
                var aliyun = models.getAliyun();
                model.setAuthType(ModelAuthType.ALIYUN_AK);
                auth.setAkId(aliyun.getAkId()).setAkSecret(aliyun.getAkSecret()).setAppKey(aliyun.getAppKey())
                        .setRegion("cn-shanghai").setTokenEndpoint("https://nls-meta.cn-shanghai.aliyuncs.com/");
            }
        }
        return model;
    }
}
