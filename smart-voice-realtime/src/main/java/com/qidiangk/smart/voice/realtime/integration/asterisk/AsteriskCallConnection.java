package com.qidiangk.smart.voice.realtime.integration.asterisk;

import com.qidiangk.smart.voice.realtime.api.CallConnection;
import com.qidiangk.smart.voice.asterisk.agi.fastagi.support.AgiSupport;
import java.util.Objects;

/** 现有 AGI 业务入口通过此适配进入统一门面；默认电话入口自动创建。 */
public record AsteriskCallConnection(AgiSupport support) implements CallConnection {
    public AsteriskCallConnection { Objects.requireNonNull(support, "缺少电话通道"); }
    @Override
    public String id() { return support.getUniqueId(); }
    @Override
    public String channelName() { return support.getName(); }
    @Override
    public String caller() { return support.getPhone(); }
}
