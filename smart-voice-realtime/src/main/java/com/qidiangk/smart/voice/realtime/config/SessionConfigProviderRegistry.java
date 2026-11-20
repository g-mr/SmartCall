package com.qidiangk.smart.voice.realtime.config;

import com.qidiangk.smart.voice.realtime.api.CallConnection;
import com.qidiangk.smart.voice.realtime.api.RealtimeSessionConfigProvider;
import com.qidiangk.smart.voice.realtime.model.RealtimeSessionConfig;
import java.util.List;

/** 显式枚举所有 Bean，@Primary 也不能隐藏配置歧义。 */
public final class SessionConfigProviderRegistry {
    private final RealtimeSessionConfigProvider provider;
    public SessionConfigProviderRegistry(List<RealtimeSessionConfigProvider> providers,
                                         RealtimeTelephoneProperties properties) {
        if (providers.size() > 1) {
            throw new IllegalStateException("只能有一个 RealtimeSessionConfigProvider Bean，实际=" + providers.size());
        }
        if (properties.isEnabled() && providers.isEmpty()) {
            throw new IllegalStateException("启用默认电话入口必须提供一个 RealtimeSessionConfigProvider Bean");
        }
        provider = providers.isEmpty() ? null : providers.getFirst();
    }
    public RealtimeSessionConfig provide(CallConnection call) {
        if (provider == null) { throw new IllegalStateException("未配置 RealtimeSessionConfigProvider"); }
        return java.util.Objects.requireNonNull(provider.provide(call), "Provider 返回的会话 DTO 不能为空");
    }
}
