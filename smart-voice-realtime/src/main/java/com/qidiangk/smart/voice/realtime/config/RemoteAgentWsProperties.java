package com.qidiangk.smart.voice.realtime.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties("smart.realtime.customize.ws")
public class RemoteAgentWsProperties {
    /** AUTO 复用 Servlet 容器；非 Servlet 项目使用独立端口，不改变宿主 Web 栈。 */
    public enum Mode { AUTO, SERVLET, EMBEDDED }
    private Mode mode = Mode.AUTO;
    private String path = "/ws/realtime";
    private String bindAddress = "0.0.0.0";
    private int port = 9011;
}
