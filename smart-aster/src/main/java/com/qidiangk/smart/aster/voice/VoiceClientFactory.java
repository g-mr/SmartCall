package com.qidiangk.smart.aster.voice;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import top.jpower.core.util.utils.Fc;

import java.util.Collections;
import java.util.List;

/**
 * 音色注册客户端工厂
 *
 * @author mr.g
 */
@Slf4j
@Component
public class VoiceClientFactory {

    private final List<VoiceClient> clients;

    public VoiceClientFactory(List<VoiceClient> clients) {
        this.clients = clients;
        log.info("[Enrollment] 已注册音色注册客户端: {}",
                clients.stream().map(c -> c.provider() + "(" + c.getClass().getSimpleName() + ")").toList());
    }

    /**
     * 按厂商解析音色注册客户端
     *
     * @param provider 厂商标识（{@link com.qidiangk.smart.aster.dbs.entity.model.ModelDO#getProvider()}）
     * @return 匹配的客户端
     * @throws IllegalStateException 未找到匹配客户端
     */
    public VoiceClient resolve(String provider) {
        if (Fc.isBlank(provider)) {
            throw new IllegalStateException("模型未配置厂商(provider), 无法路由音色注册客户端");
        }
        for (VoiceClient client : clients) {
            if (provider.equalsIgnoreCase(client.provider())) {
                return client;
            }
        }
        throw new IllegalStateException("未找到厂商[" + provider + "]对应的音色注册客户端, 请确认已注册对应 EnrollmentClient 实现");
    }

    /**
     * 所有已注册的音色注册客户端
     *
     * @return 客户端列表（不可变）
     */
    public List<VoiceClient> clients() {
        return Collections.unmodifiableList(clients);
    }
}
