package com.qidiangk.smart.voice.realtime.api;

/** AMI 提交结果不是接听结果；callId 在进入对话后可用于框架通话控制。 */
public record OutboundCallReference(String callId, Submission submission) {
    public enum Submission { ACCEPTED, UNKNOWN }
}
