package com.qidiangk.smart.aster.service.support;

import cn.hutool.core.util.StrUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Component;
import top.jpower.core.util.utils.Fc;

import java.util.concurrent.TimeUnit;

import static com.qidiangk.smart.aster.constants.ConstantUtil.AGENT_BUSY;
import static com.qidiangk.smart.aster.constants.ConstantUtil.MOBILE_LEG;

/**
 * 手机坐席成员腿关联 + 忙闲锁注册中心（唯一事实源）。
 * <p>
 * 手机成员经中继外呼时，队列拨号串为 {@code PJSIP/{号码}@{线路ID}}，生成的成员腿通道名为
 * {@code PJSIP/{线路ID}-{序号}}，被叫号码不出现在通道名中，导致 Listener 用
 * {@code subBetween(channel,"/","-")} 反解出的是【线路】而非【坐席】，进而把成员腿误判为线路呼入。
 * <p>
 * 修复方案（纯 Java、零 dialplan）：全局监听 AgentCalled/AgentConnect，命中手机成员时把
 * {@code 成员腿 uniqueid -> agentId|callInfoId} 写入 Redis（{@code MOBILE_LEG:}），后续各通道事件
 * 用 {@link #agentId(String)} 关联判定，改走坐席腿逻辑。忙闲锁（{@code AGENT_BUSY:}）用于手机成员
 * 接通即置忙，防并发二次路由。
 *
 * @author mr.g
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MobileLegRegistry {

    private final RedissonClient redissonClient;

    /**
     * 关联/忙闲锁 TTL：覆盖单通通话时长并留足缓冲，防通话异常未复位导致的键泄漏。
     */
    private static final long TTL_SECONDS = 12 * 60 * 60L;

    private static final String SEP = "|";

    /**
     * 是否手机成员：由 {@code queue_members.interface} 是否含 {@code @}（中继串）派生（决策基线事实源）。
     */
    public boolean isMobileMember(String memberInterface) {
        return Fc.isNotBlank(memberInterface) && memberInterface.contains("@");
    }

    /**
     * 建立成员腿关联：{@code 成员腿 uniqueid -> agentId|callInfoId}。
     */
    public void bind(String agentLegUniqueId, String agentId, Long callInfoId) {
        if (Fc.isBlank(agentLegUniqueId) || Fc.isBlank(agentId)) {
            log.warn("[MobileLeg] bind 入参为空，跳过关联, uniqueId={}, agentId={}", agentLegUniqueId, agentId);
            return;
        }
        String value = agentId + SEP + Fc.toStr(callInfoId);
        redissonClient.getBucket(MOBILE_LEG + agentLegUniqueId).set(value, TTL_SECONDS, TimeUnit.SECONDS);
        log.info("[MobileLeg] bind 建立成员腿关联, key={}{}", MOBILE_LEG, agentLegUniqueId);
    }

    /**
     * 成员腿 uniqueid 是否已建立手机坐席关联。
     */
    public boolean contains(String agentLegUniqueId) {
        return Fc.isNotBlank(agentLegUniqueId)
                && redissonClient.getBucket(MOBILE_LEG + agentLegUniqueId).isExists();
    }

    /**
     * 取成员腿关联的坐席标识（agentId），无关联返回 null。
     */
    public String agentId(String agentLegUniqueId) {
        if (Fc.isBlank(agentLegUniqueId)) {
            return null;
        }
        Object value = redissonClient.getBucket(MOBILE_LEG + agentLegUniqueId).get();
        if (Fc.isNull(value)) {
            log.debug("[MobileLeg] agentId 未命中关联(非成员腿或关联已解除/未建立), uniqueId={}", agentLegUniqueId);
            return null;
        }
        return StrUtil.subBefore(value.toString(), SEP, false);
    }

    /**
     * 解除成员腿关联（成员腿挂机后调用）。
     */
    public void unbind(String agentLegUniqueId) {
        if (Fc.isNotBlank(agentLegUniqueId)) {
            redissonClient.getBucket(MOBILE_LEG + agentLegUniqueId).delete();
            log.info("[MobileLeg] unbind 解除成员腿关联, uniqueId={}", agentLegUniqueId);
        }
    }

    /**
     * 置忙：手机成员接通即置忙闲锁（与 AttendServiceImpl#isInCall 共用同一 key）。
     */
    public void markBusy(String agentId) {
        if (Fc.isNotBlank(agentId)) {
            redissonClient.getBucket(AGENT_BUSY + agentId).set("1", TTL_SECONDS, TimeUnit.SECONDS);
        }
    }

    /**
     * 是否忙（忙闲锁存在）。
     */
    public boolean isBusy(String agentId) {
        return Fc.isNotBlank(agentId) && redissonClient.getBucket(AGENT_BUSY + agentId).isExists();
    }

    /**
     * 解除忙闲锁（成员腿挂机后调用）。
     */
    public void clearBusy(String agentId) {
        if (Fc.isNotBlank(agentId)) {
            redissonClient.getBucket(AGENT_BUSY + agentId).delete();
        }
    }
}
