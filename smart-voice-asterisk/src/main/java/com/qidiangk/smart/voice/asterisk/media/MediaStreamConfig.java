package com.qidiangk.smart.voice.asterisk.media;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import com.qidiangk.smart.voice.asterisk.properties.AsteriskMediaProperties;

/**
 * 实时媒体流自动配置
 * <br />
 * AGI 的播放/收听自动切换为实时流模式；
 *
 * @author mr.g
 */
@AutoConfiguration
@EnableConfigurationProperties(AsteriskMediaProperties.class)
public class MediaStreamConfig {

    @Bean
    @ConditionalOnMissingBean
    public AudioSocketSessionManager audioSocketSessionManager() {
        return new AudioSocketSessionManager();
    }

    @Bean
    @ConditionalOnMissingBean
    public AudioSocketServer audioSocketServer(AsteriskMediaProperties properties, AudioSocketSessionManager sessionManager) {
        return new AudioSocketServer(properties, sessionManager);
    }

}
