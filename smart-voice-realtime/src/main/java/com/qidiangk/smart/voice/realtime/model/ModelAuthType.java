package com.qidiangk.smart.voice.realtime.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** 模型连接的认证方式；凭证由 {@link ModelAuthConfig} 提供。 */
public enum ModelAuthType {
    NONE("none"),
    API_KEY("api_key"),
    ALIYUN_AK("aliyun_ak"),
    ALIYUN_TOKEN("aliyun_token"),
    DOUBAO_APP("doubao_app"),
    CUSTOM("custom");

    private final String code;

    ModelAuthType(String code) {
        this.code = code;
    }

    @JsonValue
    public String getCode() {
        return code;
    }

    @JsonCreator
    public static ModelAuthType of(String code) {
        if (code == null || code.isBlank()) { return API_KEY; }
        for (ModelAuthType value : values()) {
            if (value.code.equalsIgnoreCase(code.trim())) { return value; }
        }
        throw new IllegalArgumentException("未知的模型认证方式");
    }
}
