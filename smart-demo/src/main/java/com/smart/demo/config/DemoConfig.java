package com.smart.demo.config;

import com.qidiangk.smart.voice.realtime.api.RealtimeSessionConfigProvider;
import com.qidiangk.smart.voice.realtime.model.BoundModel;
import com.qidiangk.smart.voice.realtime.model.ExecutionMode;
import com.qidiangk.smart.voice.realtime.model.RealtimeSessionConfig;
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
                .setSlot("asr")
                .setProvider("dashscope")
                .setAdapter("fun_asr_realtime")
                .setModel("fun-asr-realtime")
                .setEndpoint("wss://ws-4w7oj6fv6rvq6zmm.cn-beijing.maas.aliyuncs.com/api-ws/v1/inference")
                .setAuthType("api_key")
                .setAuthConfig(Map.of(
                        "api_key", "xxxxxx"))
                .setParams(Map.of("max_sentence_silence", 250));




        var llm = new BoundModel()
                .setSlot("llm")
                .setProvider("generation")
                .setAdapter("qwen3.8-flash")
                .setModel("fun-asr-realtime")
                .setEndpoint("https://ws-4w7oj6fv6rvq6zmm.cn-beijing.maas.aliyuncs.com/api/v1/services/aigc/multimodal-generation/generation")
                .setAuthType("api_key")
                .setAuthConfig(Map.of(
                        "api_key", "xxxxx"))
                .setParams(Map.of(
                        "enable_thinking", false,
                        "enable_search", false,
                        "temperature", 0.3,
                        "reasoning_effort", "medium"));




        var tts = new BoundModel()
                .setSlot("tts")
                .setProvider("doubao")
                .setAdapter("seed_tts")
                .setModel("seed-tts-2.0")
                .setEndpoint("wss://openspeech.bytedance.com/api/v3/tts/bidirection")
                .setAuthType("doubao_app")
                .setAuthConfig(Map.of(
                        "app_id", "xxxxxxx",
                        "access_token", "xxxxx"))
                .setVoice("zh_female_vv_uranus_bigtts")
                .setParams(Map.of("speech_rate", 0, "loudness_rate", 0));
        return new RealtimeSessionConfig()
                .setExecutionMode(ExecutionMode.PYTHON_AGENT)
                .setGreeting("您好，我是智能语音助手，请问有什么可以帮您？")
                .setInstructions("你是一位电话语音助手，请用简短、自然的中文回答对方的问题。")
                .setModels(List.of(asr, llm, tts));
    }

}
