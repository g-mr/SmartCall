package com.qidiangk.smart.voice.realtime.integration.asterisk;

import cn.hutool.core.util.StrUtil;
import com.qidiangk.smart.voice.realtime.integration.livekit.LiveKitProperties;
import org.asteriskjava.manager.event.AbstractAgentEvent;
import org.asteriskjava.manager.event.AbstractChannelEvent;
import org.asteriskjava.manager.event.AbstractHoldEvent;
import org.asteriskjava.manager.event.AgentCalledEvent;
import org.asteriskjava.manager.event.ManagerEvent;
import org.asteriskjava.manager.event.QueueEvent;
import org.asteriskjava.manager.event.VarSetEvent;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** AMI 通道角色识别：业务线路／坐席与 LiveKit 内部媒体腿不能共用业务状态处理。 */
public class AmiChannelClassifier {

    private static final Pattern SIP_CHANNEL = Pattern.compile("^(?:PJSIP|SIP)/(.+)-[0-9a-fA-F]+(?:<ZOMBIE>)?$");

    private final java.util.function.Supplier<String> trunk;

    public AmiChannelClassifier(LiveKitProperties legacy) { this(new AsteriskBridgeProperties(), legacy); }
    public AmiChannelClassifier(AsteriskBridgeProperties bridge, LiveKitProperties legacy) {
        trunk = () -> bridge.sipTrunk(legacy);
    }

    /**
     * PJSIP/SIP 通道为 technology/endpoint-sequence，endpoint 本身允许包含连字符。
     * 其他技术保持原有解析方式，不把 Local 通道或拨号目标猜成 SIP 终端。
     */
    public static String endpointName(String channel) {
        if (channel == null) {
            return null;
        }
        if (channel.startsWith("PJSIP/") || channel.startsWith("SIP/")) {
            Matcher matcher = SIP_CHANNEL.matcher(channel);
            return matcher.matches() ? matcher.group(1) : null;
        }
        return StrUtil.subBetween(channel, "/", "-");
    }

    public boolean isLiveKitMediaChannel(String channel) {
        String trunk = this.trunk.get();
        // Dialer 使用的正是此 PJSIP endpoint。按端点全名匹配，禁止按 livekit 前缀、
        // context、房间号或 linkedId 过滤，以免同一通电话的用户腿／转接坐席一起被跳过。
        return StrUtil.isNotBlank(trunk) && channel != null && channel.startsWith("PJSIP/")
                && trunk.equals(endpointName(channel));
    }

    public boolean isLiveKitMediaEvent(ManagerEvent event) {
        // Asterisk-Java 的 VarSet／Hold／队列事件并非都继承 AbstractChannelEvent。
        // 只取事件所属的 channel，不能用 destChannel（那仍可能是用户腿的业务事件）。
        String channel = switch (event) {
            case AbstractChannelEvent e -> e.getChannel();
            case AbstractAgentEvent e -> e.getChannel();
            case AgentCalledEvent e -> e.getChannel();
            case AbstractHoldEvent e -> e.getChannel();
            case QueueEvent e -> e.getChannel();
            case VarSetEvent e -> e.getChannel();
            case null, default -> null;
        };
        return isLiveKitMediaChannel(channel);
    }
}
