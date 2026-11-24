package com.qidiangk.smart.voice.realtime.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** 只控制框架默认电话入口；现有业务 AGI 入口可直接传 DTO，不需开启。 */
@Data
@ConfigurationProperties("smart.realtime.telephone")
public class RealtimeTelephoneProperties {
    private boolean enabled;
    /** 基础外呼的实例专属回调，如 agi://app-host:4573/realtime.agi。 */
    private String advertisedAgiUrl;
    private int maxPendingOutboundCalls = 1024;
}
