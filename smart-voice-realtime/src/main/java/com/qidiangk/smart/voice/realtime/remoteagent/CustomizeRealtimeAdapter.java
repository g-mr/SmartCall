package com.qidiangk.smart.voice.realtime.remoteagent;

import com.qidiangk.smart.voice.realtime.routing.RealtimeNodeIdentity;
import com.qidiangk.smart.voice.realtime.integration.livekit.LiveKitClient;
import com.qidiangk.smart.voice.realtime.remoteagent.ws.CustomizeWsBinder;
import com.qidiangk.smart.voice.realtime.model.RealtimeModelAdapter;
import com.qidiangk.smart.voice.realtime.model.RealtimeModelSession;
import com.qidiangk.smart.voice.realtime.model.RealtimeSessionConfig;
import com.qidiangk.smart.voice.realtime.model.RealtimeSessionListener;
import lombok.extern.slf4j.Slf4j;

/**
 * customize 端对端实时适配策略（{@code provider=customize}，方案 §6.1 L371）。
 * <p>
 * 与 DashScope「厂商 SDK 直连」不同：customize 的模型管线在 smart-voice-agent（Python），Java 侧只做<b>控制面 owner</b>——
 * 经 {@link LiveKitClient} 建房派发、{@link CustomizeWsBinder} 绑定 holder、下发 {@code session.hello} 快照、
 * 桥接 turn-gating 授权决策；音频不经 JVM（电话↔Asterisk↔livekit-sip↔LiveKit↔smart-voice-agent，§6.1 L365）。
 * <p>
 * 以精确 provider 注册（{@code RealtimeModelAdapterFactory} 按 provider 不区分大小写匹配 + {@link #supports} 恒真），
 * 不抢占 DashScope；持有 L1-L4 制品 bean 与拨号器注册表，{@link #createSession} 组装 owner 会话。
 * 无需 {@code @Order}——customize 仅此一个适配器，工厂按精确 provider 命中。
 *
 * @author mr.g
 */
@Slf4j
public class CustomizeRealtimeAdapter implements RealtimeModelAdapter {

    /** 厂商标识（字典 MODEL_PROVIDER；与 Python providers 注册键的 llm/stt/tts provider 属不同维度）。 */
    public static final String PROVIDER = "customize";

    private final CustomizeWsBinder binder;
    private final LiveKitClient livekit;
    private final CustomizeSnapshotAssembler assembler;
    private final RealtimeNodeIdentity identity;
    private final CustomizeRoomDialerRegistry dialerRegistry;

    public CustomizeRealtimeAdapter(CustomizeWsBinder binder, LiveKitClient livekit,
                                    CustomizeSnapshotAssembler assembler, RealtimeNodeIdentity identity,
                                    CustomizeRoomDialerRegistry dialerRegistry) {
        this.binder = binder;
        this.livekit = livekit;
        this.assembler = assembler;
        this.identity = identity;
        this.dialerRegistry = dialerRegistry;
    }

    @Override
    public String provider() {
        return PROVIDER;
    }

    /** 电话侧输入恒 8kHz（{@code AudioConfig.phone_input} 强制，与快照装配器单一来源一致）。 */
    @Override
    public Integer getInputSampleRate(RealtimeSessionConfig config) {
        return CustomizeSnapshotAssembler.INPUT_SAMPLE_RATE;
    }

    /** 电话输出恒为 8kHz；模型接口采样率由绑定 params.sample_rate 指定。 */
    @Override
    public Integer getOutputSampleRate(RealtimeSessionConfig config) {
        return assembler.outputSampleRate(config);
    }

    /**
     * 组装 owner 会话。拨号器按 {@code config.getSessionId()} 从注册表解析（L7 派发前已注册）；
     * 未注册时仍构造会话，由 {@link CustomizeRealtimeSession#connect()} 转为明确异常快速失败。
     */
    @Override
    public RealtimeModelSession createSession(RealtimeSessionConfig config, RealtimeSessionListener listener) {
        CustomizeRoomDialer dialer = dialerRegistry.resolve(config.getSessionId());
        return new CustomizeRealtimeSession(this, config, listener, dialer);
    }

    // ─────────────── 供同包会话访问的协作 bean（会话不重复注入，沿用 Bailian 适配器持有模式） ───────────────

    CustomizeWsBinder binder() {
        return binder;
    }

    LiveKitClient livekit() {
        return livekit;
    }

    CustomizeSnapshotAssembler assembler() {
        return assembler;
    }

    RealtimeNodeIdentity identity() {
        return identity;
    }
}
