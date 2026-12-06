package com.qidiangk.smart.voice.realtime.remoteagent;

/** 电话桥接与远端资源生命周期分开。阻塞操作只在电话所有者线程执行。 */
@FunctionalInterface
public interface RoomBridge {
    int bridge(String uuid, String host, int port) throws Exception;
}
