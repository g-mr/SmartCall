package com.qidiangk.smart.voice.realtime.routing;

/** Redis RPC 窄接口。版本化 JSON 与业务对象隔离，禁止注册通用反射／脚本执行入口。 */
public interface RealtimeCommandEndpoint {
    String execute(String commandJson);
}
