package com.qidiangk.smart.voice.realtime.config;

import org.springframework.boot.autoconfigure.AutoConfigurationImportFilter;
import org.springframework.boot.autoconfigure.AutoConfigurationMetadata;
import org.springframework.context.EnvironmentAware;
import org.springframework.core.env.Environment;
import org.springframework.util.ClassUtils;

/** 电话基础服务按部署配置启用，避免仅引用 JAR 就连接 AMI 或占用电话端口。 */
public final class AsteriskInfrastructureImportFilter implements AutoConfigurationImportFilter, EnvironmentAware {
    private Environment environment;
    @Override public void setEnvironment(Environment environment) { this.environment = environment; }
    @Override public boolean[] match(String[] names, AutoConfigurationMetadata metadata) {
        boolean[] matches = new boolean[names.length];
        boolean agi = configured("asterisk.agi.port");
        boolean ami = configured("asterisk.ami.host");
        boolean media = configured("asterisk.media.stream.port") || agi;
        for (int i = 0; i < names.length; i++) {
            String name = names[i];
            matches[i] = name == null || switch (name) {
                case "com.qidiangk.smart.voice.asterisk.agi.config.AgiConfig" -> agi;
                case "com.qidiangk.smart.voice.asterisk.ami.AmiConfig" -> ami;
                case "com.qidiangk.smart.voice.asterisk.media.MediaStreamConfig" -> media;
                case "com.qidiangk.smart.voice.asterisk.ami.service.AmiPJSipService",
                     "com.qidiangk.smart.voice.asterisk.ami.AmiEventEmitter",
                     "com.qidiangk.smart.voice.asterisk.ami.listener.LinkedCountInitializer" -> ami;
                case "top.jpower.core.exception.handler.JpowerExceptionHandler",
                     "top.jpower.core.exception.config.JpowerLogConfig" -> present("jakarta.servlet.http.HttpServletRequest")
                        && present("org.springframework.web.servlet.DispatcherServlet")
                        && present("jakarta.validation.ConstraintViolationException");
                case "top.jpower.core.util.support.mail.MailHelper" -> present("javax.mail.Session");
                default -> true;
            };
        }
        return matches;
    }
    private boolean configured(String key) {
        return environment != null && !environment.getProperty(key, "").isBlank();
    }
    private boolean present(String name) { return ClassUtils.isPresent(name, ClassUtils.getDefaultClassLoader()); }
}
