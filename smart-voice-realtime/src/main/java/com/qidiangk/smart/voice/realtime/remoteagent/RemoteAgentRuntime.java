package com.qidiangk.smart.voice.realtime.remoteagent;

import com.qidiangk.smart.voice.realtime.integration.livekit.LiveKitClient;
import com.qidiangk.smart.voice.realtime.integration.livekit.LiveKitProperties;
import com.qidiangk.smart.voice.realtime.remoteagent.ws.CustomizeWsBinder;
import lombok.RequiredArgsConstructor;
import com.qidiangk.smart.voice.realtime.integration.asterisk.AgiRoomDialer;
import com.qidiangk.smart.voice.realtime.integration.asterisk.AsteriskBridgeProperties;
import com.qidiangk.smart.voice.asterisk.agi.fastagi.support.AgiSupport;

/** 远端媒体/上下文装配只由框架调用。 */
@RequiredArgsConstructor
public class RemoteAgentRuntime {
    private final LiveKitProperties properties;
    private final LiveKitClient livekit;
    private final CustomizeWsBinder binder;
    private final CustomizeRoomDialerRegistry registry;
    private final AsteriskBridgeProperties bridge;

    public CustomizeRoomDialer create(AgiSupport support) {
        return new RemoteAgentContext(new AgiRoomDialer(support, bridge.sipTrunk(properties), bridge.dialTimeoutSeconds(properties)), livekit, binder);
    }
    public void register(String id, CustomizeRoomDialer context) { registry.register(id, context); }
    public void unregister(String id, CustomizeRoomDialer context) { registry.unregister(id, context); }
}
