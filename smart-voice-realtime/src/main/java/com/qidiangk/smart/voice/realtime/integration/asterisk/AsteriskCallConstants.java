package com.qidiangk.smart.voice.realtime.integration.asterisk;

/** 电话应用参数，与宿主技能和业务枚举无关。 */
public final class AsteriskCallConstants {
    private AsteriskCallConstants() { }
    public static final String DIAL_APP = "Dial";
    public static final String AUDIOSOCKET_APP = "AudioSocket";
    public static final String TRANSFER_DIAL_OPTIONS = "gr";
    public static final String DIAL_STATUS_ANSWER = "ANSWER";
    public static final String DIAL_TARGET_PREFIX = "PJSIP/";
    public static final String QUEUE_APP = "Queue";
    public static final String QUEUE_ARG_UNUSED = "";
    // c: 坐席挂机后继续 AGI，n: 超时后退出，r: 等待期间播放回铃音。
    public static final String QUEUE_OPTIONS = "cnr";
    public static final String VAR_ABANDONED = "ABANDONED";
    public static final String VAR_ANSWERED_TIME = "ANSWEREDTIME";
    public static final String VAR_DIAL_STATUS = "DIALSTATUS";
    public static final String VAR_QUEUE_STATUS = "QUEUESTATUS";
    public static final String VAR_QUEUE_WAIT = "QUEUEWAIT";
}
