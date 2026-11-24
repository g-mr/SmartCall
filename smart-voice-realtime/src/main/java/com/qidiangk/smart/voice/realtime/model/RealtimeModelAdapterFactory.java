package com.qidiangk.smart.voice.realtime.model;

import lombok.extern.slf4j.Slf4j;
import top.jpower.core.util.utils.Fc;

import java.util.List;

/**
 * 端对端实时模型适配策略工厂，按配置的厂商路由到对应适配器。
 *
 * @author mr.g
 */
@Slf4j
public class RealtimeModelAdapterFactory {

    private final List<RealtimeModelAdapter> adapters;

    public RealtimeModelAdapterFactory(List<RealtimeModelAdapter> adapters) {
        this.adapters = List.copyOf(adapters);
        log.info("[Realtime] 已注册端对端实时模型适配器: {}",
                adapters.stream().map(a -> a.provider() + "(" + a.getClass().getSimpleName() + ")").toList());
    }

    /** 按配置解析适配策略 */
    public RealtimeModelAdapter resolve(RealtimeSessionConfig config) {
        String provider = config.getProvider();
        if (Fc.isBlank(provider)) {
            throw new IllegalStateException("智能体未配置厂商(provider), 无法路由端对端实时模型");
        }
        for (RealtimeModelAdapter adapter : adapters) {
            if (provider.equalsIgnoreCase(adapter.provider()) && adapter.supports(config)) {
                return adapter;
            }
        }
        throw new IllegalStateException("未找到厂商[" + provider + "]对应的端对端实时模型适配器, 请确认已注册对应 RealtimeModelAdapter 实现");
    }
}
