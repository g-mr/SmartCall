package com.qidiangk.smart.voice.realtime.integration.asterisk;

import com.qidiangk.smart.voice.realtime.integration.livekit.LiveKitProperties;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** 电话出局接入参数；旧 livekit 前缀保留为兼容回退。 */
@Data
@ConfigurationProperties("smart.realtime.asterisk.bridge")
public class AsteriskBridgeProperties {
    private String sipTrunk;
    private Integer dialTimeoutSeconds;
    public String sipTrunk(LiveKitProperties legacy) {
        return sipTrunk == null || sipTrunk.isBlank() ? legacy.getSipTrunk() : sipTrunk;
    }
    public int dialTimeoutSeconds(LiveKitProperties legacy) {
        return dialTimeoutSeconds == null ? legacy.getDialTimeoutSeconds() : dialTimeoutSeconds;
    }
}
