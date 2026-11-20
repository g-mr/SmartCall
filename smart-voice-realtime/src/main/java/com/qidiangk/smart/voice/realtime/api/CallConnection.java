package com.qidiangk.smart.voice.realtime.api;

/** 已接入电话的句柄；业务无需访问电话协议或媒体对象。 */
public interface CallConnection {
    String id();
    String channelName();
    String caller();
}
