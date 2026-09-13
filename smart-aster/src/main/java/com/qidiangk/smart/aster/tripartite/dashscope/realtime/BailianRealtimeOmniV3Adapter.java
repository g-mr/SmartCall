package com.qidiangk.smart.aster.tripartite.dashscope.realtime;

import com.qidiangk.smart.aster.realtime.model.RealtimeModelAdapter;
import com.qidiangk.smart.aster.realtime.model.RealtimeModelSession;
import com.qidiangk.smart.aster.realtime.model.RealtimeSessionConfig;
import com.qidiangk.smart.aster.realtime.model.RealtimeSessionListener;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * 阿里云百炼 Omni V3 协议端对端实时模型适配策略
 * <p>
 * 适配模型：{@link #OMNI_MODELS} 中声明的 Omni 系列模型。
 * <p>
 * 协议特征：固定 16kHz 输入 / 24kHz 输出，扁平音频格式字段，文本注入通过 response.create.instructions 实现。
 *
 * @author mr.g
 * @see BailianRealtimeOmniV3Session
 */
@Slf4j
@Component
@Order(1)
public class BailianRealtimeOmniV3Adapter implements RealtimeModelAdapter {

    /** 厂商标识 */
    public static final String PROVIDER = "dashscope";

    /** 适配的 Omni V3 协议模型 */
    static final Set<String> OMNI_MODELS = Set.of(
            "qwen3-omni-flash-realtime", "qwen-omni-turbo-realtime");

    /** 固定输入采样率（Hz） */
    public static final int INPUT_RATE = 16000;

    /** 固定输出采样率（Hz） */
    public static final int OUTPUT_RATE = 24000;

    @Override
    public String provider() {
        return PROVIDER;
    }

    /** 仅支持 {@link #OMNI_MODELS} 中声明的模型 */
    @Override
    public boolean supports(RealtimeSessionConfig config) {
        return config != null && OMNI_MODELS.contains(config.getModel().toLowerCase());
    }

    @Override
    public Integer getOutputSampleRate(RealtimeSessionConfig config) {
        return OUTPUT_RATE;
    }

    @Override
    public Integer getInputSampleRate(RealtimeSessionConfig config) {
        return INPUT_RATE;
    }

    @Override
    public RealtimeModelSession createSession(RealtimeSessionConfig config, RealtimeSessionListener listener) {
        return new BailianRealtimeOmniV3Session(this, config, listener);
    }
}
