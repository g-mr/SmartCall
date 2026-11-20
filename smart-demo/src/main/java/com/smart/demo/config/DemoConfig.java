package com.smart.demo.config;

import com.qidiangk.smart.voice.realtime.api.RealtimeSessionConfigProvider;
import com.qidiangk.smart.voice.realtime.model.ExecutionMode;
import com.qidiangk.smart.voice.realtime.model.RealtimeSessionConfig;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * 电话示例
 *
 * @author mr.g
 * @date 2026/11/19 11:47
 */
@Configuration
public class DemoConfig {

//    @Bean
//    RealtimeSessionConfigProvider conversationConfig() {
//        return new RealtimeSessionConfig()
//                .setExecutionMode(ExecutionMode.PYTHON_AGENT)
//                .setModels(List.of(asrModel, llmModel, ttsModel))
//                .setInstructions("业务提示词");
//    }

}
