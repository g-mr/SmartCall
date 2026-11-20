package com.qidiangk.smart.voice.realtime.api;

import com.qidiangk.smart.voice.realtime.model.RealtimeSessionConfig;

/** 自动来电入口的唯一配置提供者；每次调用返回本通电话的 DTO，不缓存运行状态。 */
@FunctionalInterface
public interface RealtimeSessionConfigProvider {
    RealtimeSessionConfig provide(CallConnection call);
}
