package com.qidiangk.smart.voice.realtime.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** 框架模型槽位，与宿主的模型类型编码无关。 */
public enum ModelSlot {
    LLM("llm"),
    ASR("asr"),
    TTS("tts"),
    REALTIME("realtime");

    private final String slot;

    ModelSlot(String slot) {
        this.slot = slot;
    }

    @JsonValue
    public String getSlot() {
        return slot;
    }

    /** 兼容历史 stt 槽名；未知槽位直接拒绝。 */
    @JsonCreator
    public static ModelSlot of(String slot) {
        if (slot == null) { return null; }
        if ("stt".equalsIgnoreCase(slot.trim())) { return ASR; }
        for (ModelSlot value : values()) {
            if (value.slot.equalsIgnoreCase(slot.trim())) { return value; }
        }
        throw new IllegalArgumentException("未知的模型槽位");
    }
}
