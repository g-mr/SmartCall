package com.qidiangk.smart.voice.realtime.integration.asterisk;

import com.qidiangk.smart.voice.realtime.remoteagent.RoomBridge;
import lombok.extern.slf4j.Slf4j;
import com.qidiangk.smart.voice.asterisk.agi.fastagi.support.AgiSupport;
import top.jpower.core.util.utils.Fc;
import java.util.Objects;

/** 仅负责电话进入指定房间；不拥有房间、Agent、历史或音频归档。 */
@Slf4j
public final class AgiRoomDialer implements RoomBridge {
    private final AgiSupport support;
    private final String sipTrunk;
    private final int dialTimeoutSeconds;
    public AgiRoomDialer(AgiSupport support, String sipTrunk, int dialTimeoutSeconds) {
        this.support = Objects.requireNonNull(support, "AgiRoomDialer 缺 AgiSupport");
        if (Fc.isBlank(sipTrunk)) {
            // 部署级 misconfig：无出局中继即无法把 caller 桥进 LiveKit 房间，构造期快速失败（早于建房，无资源泄漏）
            throw new IllegalArgumentException("customize 派发缺 SIP 出局中继(smart.realtime.customize.livekit.sip-trunk)");
        }
        if (dialTimeoutSeconds <= 0) {
            throw new IllegalArgumentException("customize Dial 超时必须为正数(秒), 实际=" + dialTimeoutSeconds);
        }
        this.sipTrunk = sipTrunk;
        this.dialTimeoutSeconds = dialTimeoutSeconds;
    }

    @Override
    public void bridge(String room) throws Exception {
        if (Fc.isBlank(room)) {
            // 未绑定即桥接属编排错误（connect() 必先 bindRoom）：快速失败，绝不静默跳过导致 caller 永远接不进房间
            throw new IllegalStateException("customize 桥接前未绑定房间名：connect() 须先 bindRoom");
        }
        String target = AsteriskCallConstants.DIAL_TARGET_PREFIX + room + "@" + sipTrunk;
        log.info("[CustomizeDialer] 桥接 caller 进 LiveKit 房间: EXEC Dial({},{},{})",
                target, dialTimeoutSeconds, AsteriskCallConstants.DIAL_OPTIONS);
        // 阻塞至通话/桥接结束；AgiHangupException 等由调用方（媒体策略/主循环）按挂机语义收敛
        support.exec(AsteriskCallConstants.DIAL_APP, target, String.valueOf(dialTimeoutSeconds), AsteriskCallConstants.DIAL_OPTIONS);
        logDialOutcome(room, target);
    }

    private void logDialOutcome(String room, String target) {
        String dialStatus;
        try {
            dialStatus = support.getVariable(AsteriskCallConstants.VAR_DIAL_STATUS);
        } catch (Exception e) {
            log.warn("[CustomizeDialer] DIALSTATUS 读取失败: room={} channel={} err={}",
                    room, support.getName(), e.getMessage());
            return;
        }
        if (AsteriskCallConstants.DIAL_STATUS_ANSWER.equalsIgnoreCase(dialStatus)) {
            log.info("[CustomizeDialer] Dial 返回(曾接通,通话/转人工结束): room={} DIALSTATUS={}", room, dialStatus);
        } else {
            log.warn("[CustomizeDialer] Dial 未接通,caller 未桥进房间: room={} target={} DIALSTATUS={} "
                            + "(常见根因:livekit-sip inbound trunk/callee dispatch 缺失或漂移,详见 sip_provision 自检日志)",
                    room, target, Fc.isBlank(dialStatus) ? "未写入" : dialStatus);
        }
    }
}
