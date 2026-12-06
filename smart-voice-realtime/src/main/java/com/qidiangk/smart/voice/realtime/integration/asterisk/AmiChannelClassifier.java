package com.qidiangk.smart.voice.realtime.integration.asterisk;

import cn.hutool.core.util.StrUtil;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Parses endpoint names in AMI channel events. */
public final class AmiChannelClassifier {

    private static final Pattern SIP_CHANNEL = Pattern.compile("^(?:PJSIP|SIP)/(.+)-[0-9a-fA-F]+(?:<ZOMBIE>)?$");

    /**
     * PJSIP/SIP 通道为 technology/endpoint-sequence，endpoint 本身允许包含连字符。
     * 其他技术保持原有解析方式，不把 Local 通道或拨号目标猜成 SIP 终端。
     */
    public static String endpointName(String channel) {
        if (channel == null) {
            return null;
        }
        if (channel.startsWith("PJSIP/") || channel.startsWith("SIP/")) {
            Matcher matcher = SIP_CHANNEL.matcher(channel);
            return matcher.matches() ? matcher.group(1) : null;
        }
        return StrUtil.subBetween(channel, "/", "-");
    }
}
