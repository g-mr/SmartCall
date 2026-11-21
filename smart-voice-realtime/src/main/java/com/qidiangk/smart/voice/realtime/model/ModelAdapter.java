package com.qidiangk.smart.voice.realtime.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** 模型适配器标识，覆盖 Java 端对端插件与 Python 内置工厂。 */
public enum ModelAdapter {
    /** 百炼端对端双工协议，Audio 与 Omni 模型共用。 */
    BAILIAN_REALTIME("bailian_realtime"),
    VLLM_OMNI("vllm_omni"),
    RESPONSES("responses"),
    CHAT_COMPLETIONS("chat_completions"),
    GENERATION("generation"),
    NLS("nls"),
    FUN_ASR_REALTIME("fun_asr_realtime"),
    QWEN_ASR_REALTIME("qwen_asr_realtime"),
    SEED_TTS("seed_tts"),
    COSYVOICE("cosyvoice"),
    QWEN_TTS("qwen_tts");

    private final String code;

    ModelAdapter(String code) {
        this.code = code;
    }

    @JsonValue
    public String getCode() {
        return code;
    }

    /** 历史配置允许未指定适配器，非空未知值直接拒绝。 */
    @JsonCreator
    public static ModelAdapter of(String code) {
        if (code == null || code.isBlank()) { return null; }
        // 兼容已有模型目录中用于区分参数族的历史标识。
        if ("bailian_audio".equalsIgnoreCase(code.trim()) || "bailian_omni".equalsIgnoreCase(code.trim())) {
            return BAILIAN_REALTIME;
        }
        for (ModelAdapter value : values()) {
            if (value.code.equalsIgnoreCase(code.trim())) { return value; }
        }
        throw new IllegalArgumentException("未知的模型适配器");
    }
}
