package com.qidiangk.smart.voice.realtime.model;

/**
 * 端对端实时模型适配策略，每个厂商/协议组合提供一个实现，新增厂商只需新增实现类。
 *
 * @author mr.g
 */
public interface RealtimeModelAdapter {

    /** 固定格式模型可用一个工厂 Bean 接入；Session 独立创建，连接延迟至 connect。 */
    static RealtimeModelAdapter of(String provider, int inputRate, int outputRate,
            java.util.function.BiFunction<RealtimeSessionConfig, RealtimeSessionListener, RealtimeModelSession> factory) {
        if (provider == null || provider.isBlank() || inputRate <= 0 || outputRate <= 0) {
            throw new IllegalArgumentException("模型厂商及音频格式不能为空");
        }
        java.util.Objects.requireNonNull(factory, "缺少模型会话工厂");
        return new RealtimeModelAdapter() {
            public String provider() { return provider; }
            public Integer getInputSampleRate(RealtimeSessionConfig config) { return inputRate; }
            public Integer getOutputSampleRate(RealtimeSessionConfig config) { return outputRate; }
            public RealtimeModelSession createSession(RealtimeSessionConfig config, RealtimeSessionListener listener) {
                return factory.apply(config, listener);
            }
        };
    }

    /**
     * 厂商标识（对应会话 DTO 的 provider，不区分大小写）
     */
    String provider();

    /**
     * 是否支持该配置（同厂商多协议时按配置路由，如根据 url scheme 选择 WebSocket/gRPC 实现）
     */
    default boolean supports(RealtimeSessionConfig config) {
        return true;
    }

    Integer getOutputSampleRate(RealtimeSessionConfig config);

    Integer getInputSampleRate(RealtimeSessionConfig config);

    /** 适配器可将模型参数映射为电话下行的语速倍数与 PCM 线性增益。 */
    default PlaybackSettings playbackSettings(RealtimeSessionConfig config) {
        return PlaybackSettings.DEFAULT;
    }

    record PlaybackSettings(double speechRate, double gain) {
        public static final PlaybackSettings DEFAULT = new PlaybackSettings(1.0, 1.0);

        public PlaybackSettings {
            if (!(speechRate >= 0.5 && speechRate <= 2.0)) {
                throw new IllegalArgumentException("电话播放语速倍数须为 0.5 到 2.0");
            }
            if (!(gain >= 0 && gain <= 2.0)) {
                throw new IllegalArgumentException("电话播放增益须为 0 到 2.0");
            }
        }
    }

    /** 创建一次实时会话（未连接状态，由编排层调用 connect） */
    RealtimeModelSession createSession(RealtimeSessionConfig config, RealtimeSessionListener listener);
}
