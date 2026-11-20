package com.qidiangk.smart.voice.realtime.routing;

/** 仅负责跨节点投递。宿主通过 Router 调用，无需感知 Redis 的寻址或 RPC 协议。 */
public interface RealtimeCommandTransport {
    RealtimeCommandResult send(RealtimeCommand command);
}
