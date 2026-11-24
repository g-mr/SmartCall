package com.qidiangk.smart.voice.realtime.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import com.fasterxml.jackson.databind.json.JsonMapper;
import lombok.Data;
import lombok.ToString;
import lombok.experimental.Accessors;

import java.util.LinkedHashMap;
import java.util.Map;

/** 模型认证配置。仅用于内存快照与安全通道传输，所有凭证均排除出 toString。 */
@Data
@Accessors(chain = true)
@ToString(onlyExplicitlyIncluded = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class ModelAuthConfig {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final TypeReference<LinkedHashMap<String, Object>> MAP_TYPE = new TypeReference<>() { };

    private String apiKey;
    private String akId;
    private String akSecret;
    @JsonProperty("appkey")
    private String appKey;
    private String tokenEndpoint;
    private String region;
    private String token;
    /** Token 的过期时间，Unix 秒级时间戳。 */
    private Long expiresAt;
    private String appId;
    private String accessToken;
    /** 自定义认证的协议名称、凭证和选项。 */
    private String scheme;
    private Map<String, String> credentials;
    private Map<String, Object> options;

    /** 宿主持久化的 snake_case 认证字段映射为框架对象。 */
    public static ModelAuthConfig from(Map<String, Object> config) {
        if (config == null) { return new ModelAuthConfig(); }
        try {
            return JSON.convertValue(config, ModelAuthConfig.class);
        } catch (IllegalArgumentException invalid) {
            throw new IllegalArgumentException("模型认证配置字段或类型无效");
        }
    }

    /** 输出协议字段名，省略未配置的字段；调用方负责附加认证 type。 */
    public Map<String, Object> toMap() {
        return JSON.convertValue(this, MAP_TYPE);
    }
}
