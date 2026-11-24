package com.qidiangk.smart.voice.realtime.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** 框架支持的模型厂商，不依赖宿主字典或文本模型 SDK。 */
public enum ModelProvider {
    DASHSCOPE("dashscope", "阿里云百炼"),
    DEEPSEEK("deepseek", "DeepSeek"),
    OPENAI("openai", "OpenAI"),
    DOUBAO("doubao", "火山引擎"),
    ALIYUN("aliyun", "阿里云智能语音交互");

    private final String key;
    private final String description;

    ModelProvider(String key, String description) {
        this.key = key;
        this.description = description;
    }

    @JsonValue
    public String getKey() {
        return key;
    }

    public String getDescription() {
        return description;
    }

    /** 未收录厂商返回 null，供宿主校验和模型目录查询使用。 */
    public static ModelProvider of(String key) {
        if (key == null || key.isBlank()) { return null; }
        for (ModelProvider value : values()) {
            if (value.key.equalsIgnoreCase(key.trim())) { return value; }
        }
        return null;
    }

    @JsonCreator
    public static ModelProvider fromKey(String key) {
        if (key == null) { return null; }
        ModelProvider value = of(key);
        if (value == null) { throw new IllegalArgumentException("未知的模型厂商"); }
        return value;
    }
}
