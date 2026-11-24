package com.qidiangk.smart.voice.realtime.integration.asterisk;

import com.qidiangk.smart.voice.realtime.api.RealtimeConversations;
import com.qidiangk.smart.voice.realtime.config.SessionConfigProviderRegistry;
import com.qidiangk.smart.voice.realtime.config.RealtimeTelephoneProperties;
import lombok.RequiredArgsConstructor;
import com.qidiangk.smart.voice.asterisk.agi.annotation.Agi;
import com.qidiangk.smart.voice.asterisk.agi.fastagi.AgiAbstractScript;
import com.qidiangk.smart.voice.asterisk.agi.fastagi.support.DefaultAgiSupport;
import com.qidiangk.smart.voice.asterisk.agi.fastagi.support.AgiSupport;

/** 默认 FastAGI 路径 realtime.agi，不依赖任何宿主数据库或呼叫中心服务。 */
@Agi(value = "realtime.agi", support = DefaultAgiSupport.class)
@RequiredArgsConstructor
public class RealtimeAgiScript extends AgiAbstractScript {
    private final RealtimeConversations conversations;
    private final SessionConfigProviderRegistry configurations;
    private final PendingConversations pending;
    private final RealtimeTelephoneProperties properties;

    @Override public void service(AgiSupport support) {
        try {
            var call = new AsteriskCallConnection(support);
            String outgoing = support.getVariable(PendingConversations.VARIABLE);
            var config = outgoing == null || outgoing.isBlank() ? incoming(call) : pending.take(outgoing, call.id());
            support.answer();
            conversations.converse(call, config);
        } finally {
            if (!support.isHangup()) { support.hangup(); }
        }
    }

    private com.qidiangk.smart.voice.realtime.model.RealtimeSessionConfig incoming(com.qidiangk.smart.voice.realtime.api.CallConnection call) {
        if (!properties.isEnabled()) { throw new IllegalStateException("未启用框架默认呼入入口"); }
        return configurations.provide(call);
    }

    @Override public void hangup(AgiSupport support) { support.thread().interrupt(); }
}
