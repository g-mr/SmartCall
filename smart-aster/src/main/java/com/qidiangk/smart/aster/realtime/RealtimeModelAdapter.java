package com.qidiangk.smart.aster.realtime;

/**
 * 端对端实时模型适配策略（Strategy）
 * <br/>
 * 每个厂商/协议组合提供一个实现（注册为 Spring Bean 即自动发现）：
 * <ul>
 *   <li>同一厂商不同协议（WebSocket、gRPC 等）可实现多个适配器，
 *       通过 {@link #supports(RealtimeSessionConfig)} 按配置（如 url 前缀、模型名）动态路由</li>
 *   <li>厂商特有的兼容性约束（如固定采样率模型）
 *       避免污染通用编排层</li>
 * </ul>
 * 新增厂商只需新增实现类，无需修改编排层与既有代码（对扩展开放，对修改关闭）。
 *
 * @author mr.g
 */
public interface RealtimeModelAdapter {

    /**
     * 厂商标识（对应智能体配置中的 provider，字典 MODEL_PROVIDER，不区分大小写）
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

    /**
     * 创建一次实时会话
     *
     * @param config   会话配置
     * @param listener 统一事件监听
     * @return 会话实例（未连接状态，由编排层调用 {@link RealtimeModelSession#connect()}）
     */
    RealtimeModelSession createSession(RealtimeSessionConfig config, RealtimeSessionListener listener);
}
