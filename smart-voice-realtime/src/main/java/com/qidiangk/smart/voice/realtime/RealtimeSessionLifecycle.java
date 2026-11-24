package com.qidiangk.smart.voice.realtime;

/** 媒体及模型连接前登记；失败时框架回滚已经登记的资源。 */
public interface RealtimeSessionLifecycle {
    void registered(RealtimeCallSession session);
    void unregistered(RealtimeCallSession session);
}
