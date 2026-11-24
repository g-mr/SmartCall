package com.qidiangk.smart.voice.realtime.api;

/** 基础外呼参数；线路、号码和重拨策略由调用方决定。channel 例如 PJSIP/号码@中继。 */
public record DialRequest(String channel, String callerId, int timeoutSeconds) {
    public DialRequest(String channel) { this(channel, null, 30); }
    public DialRequest {
        if (channel == null || channel.isBlank() || channel.length() > 2048
                || channel.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("外呼 channel 非法");
        }
        if (callerId != null && (callerId.length() > 512 || callerId.chars().anyMatch(Character::isISOControl))) {
            throw new IllegalArgumentException("外呼 callerId 非法");
        }
        if (timeoutSeconds <= 0 || timeoutSeconds > 7200) { throw new IllegalArgumentException("外呼超时须为 1 至 7200 秒"); }
    }
}
