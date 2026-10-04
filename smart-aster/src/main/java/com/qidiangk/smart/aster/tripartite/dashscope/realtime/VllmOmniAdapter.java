package com.qidiangk.smart.aster.tripartite.dashscope.realtime;

import com.qidiangk.smart.aster.realtime.model.RealtimeModelAdapter;
import com.qidiangk.smart.aster.realtime.model.RealtimeModelSession;
import com.qidiangk.smart.aster.realtime.model.RealtimeSessionConfig;
import com.qidiangk.smart.aster.realtime.model.RealtimeSessionListener;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import top.jpower.core.util.utils.Fc;
import top.jpower.core.util.utils.StringUtil;

/**
 * Omni开源模型使用VLLM推理框架 协议端对端实时模型适配策略
 *
 * <p>
 * 模型地址：<a href="https://huggingface.co/Qwen/Qwen3-Omni-30B-A3B-Instruct">Qwen3-Omni-30B-A3B-Instruct</a>
 * <p>
 * VLLM推理框架地址：<a href="https://github.com/vllm-project/vllm-omni">vllm-omni</a>
 *
 * @author mr.g
 * @see VllmOmniSession
 */
@Slf4j
@Component
@Order(1)
public class VllmOmniAdapter implements RealtimeModelAdapter {

    /** 厂商标识 */
    public static final String PROVIDER = "dashscope";

    /** 固定输入采样率（Hz） */
    public static final int INPUT_RATE = 16000;

    /** 固定输出采样率（Hz） */
    public static final int OUTPUT_RATE = 24000;

    /** 阿里云百炼服务域名（公网默认 / 海外 / 工作空间专属）：命中即归百炼适配器，本适配器只接管自建地址（如 vLLM） */
    private static final String[] BAILIAN_DOMAINS = {
            "dashscope.aliyuncs.com", "dashscope-intl.aliyuncs.com", "maas.aliyuncs.com"
    };

    @Override
    public String provider() {
        return PROVIDER;
    }

    /** url 为空表示走厂商默认（百炼公网地址），故仅非空且非百炼域名的自建/第三方地址由本适配器接管 */
    @Override
    public boolean supports(RealtimeSessionConfig config) {
        if (config == null) {
            return false;
        }
        String url = config.getUrl();
        return Fc.isNotBlank(url) && !StringUtil.containsAnyIgnoreCase(url, BAILIAN_DOMAINS);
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
        return new VllmOmniSession(config, listener);
    }
}
