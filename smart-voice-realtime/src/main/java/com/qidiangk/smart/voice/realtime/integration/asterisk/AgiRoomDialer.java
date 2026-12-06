package com.qidiangk.smart.voice.realtime.integration.asterisk;

import com.qidiangk.smart.voice.realtime.remoteagent.RoomBridge;
import lombok.extern.slf4j.Slf4j;
import com.qidiangk.smart.voice.asterisk.agi.fastagi.support.AgiSupport;
import java.util.Objects;

/** Runs the blocking telephone media application on the AGI thread. */
@Slf4j
public final class AgiRoomDialer implements RoomBridge {
    private final AgiSupport support;

    public AgiRoomDialer(AgiSupport support) {
        this.support = Objects.requireNonNull(support, "AgiRoomDialer 缺 AgiSupport");
    }

    @Override
    public int bridge(String uuid, String host, int port) {
        int result = support.exec(AsteriskCallConstants.AUDIOSOCKET_APP, uuid + "," + host + ":" + port);
        log.info("[CustomizeDialer] AudioSocket 返回: channel={} result={}", support.getName(), result);
        return result;
    }
}
