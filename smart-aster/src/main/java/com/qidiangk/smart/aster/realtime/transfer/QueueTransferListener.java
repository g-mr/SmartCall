package com.qidiangk.smart.aster.realtime.transfer;

import lombok.extern.slf4j.Slf4j;
import org.asteriskjava.manager.event.AgentConnectEvent;
import org.asteriskjava.manager.event.QueueCallerAbandonEvent;
import org.asteriskjava.manager.event.QueueCallerJoinEvent;
import org.springframework.stereotype.Component;
import top.jpower.core.asterisk.ami.annotation.AmiEvent;
import top.jpower.core.asterisk.ami.annotation.AmiListener;
import top.jpower.core.asterisk.ami.listener.EventAbstractListener;
import top.jpower.core.util.utils.Fc;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * 转人工排队过程跟踪器（AMI 事件侧）
 * <br/>
 * {@code Queue()} 应用在 AGI 线程上同步阻塞执行，排队期间的事件由 AMI 线程异步送达，
 * 本监听器按<b>呼叫者通道 uniqueid</b> 聚合这些事件，供排队返回后判定结果：
 * <ul>
 *   <li>{@link QueueCallerJoinEvent}：呼叫者已入队（含队列名与排队位次）</li>
 *   <li>{@link AgentConnectEvent}：坐席已接听（判定“转接成功”的关键信号）</li>
 *   <li>{@link QueueCallerAbandonEvent}：呼叫者在排队中放弃（多为用户挂断）</li>
 * </ul>
 * 跟踪范围由 {@link #arm} / {@link #disarm} 显式界定：仅登记过的通道会被记录，
 * 其他通话（含 IVR 流程转人工）的同类事件在此被直接忽略，互不干扰。
 * <br/>
 * 未继承 {@code LinkedEventListener}：本监听器不参与链路事件缓存与计数，
 * 避免影响 {@code RecordCallListener} 等既有 CDR 链路的事件计数配对。
 *
 * @author mr.g
 */
@Slf4j
@Component
@AmiListener({QueueCallerJoinEvent.class, AgentConnectEvent.class, QueueCallerAbandonEvent.class})
public class QueueTransferListener extends EventAbstractListener {

    /** 进行中的转接跟踪状态（key=呼叫者通道 uniqueid） */
    private final ConcurrentMap<String, TransferState> states = new ConcurrentHashMap<>();

    /**
     * 登记一次转接跟踪（排队执行前调用）
     * <br/>
     * 重复登记（同一通道再次转人工）返回全新状态，避免沿用上一轮残留标记
     *
     * @param uniqueId 呼叫者通道 uniqueid
     * @return 本次转接的状态载体，由调用方持有并在排队返回后读取
     */
    public TransferState arm(String uniqueId) {
        TransferState state = new TransferState();
        if (Fc.isNotBlank(uniqueId)) {
            states.put(uniqueId, state);
        }
        return state;
    }

    /**
     * 注销转接跟踪（排队返回后调用，无论成功失败均须释放）
     *
     * @param uniqueId 呼叫者通道 uniqueid
     */
    public void disarm(String uniqueId) {
        if (Fc.isNotBlank(uniqueId)) {
            states.remove(uniqueId);
        }
    }

    /** 呼叫者入队：记录队列名与排队位次 */
    @AmiEvent(QueueCallerJoinEvent.class)
    public void onCallerJoin(QueueCallerJoinEvent event) {
        TransferState state = states.get(event.getUniqueId());
        if (Fc.isNull(state)) {
            return;
        }
        state.queue = event.getQueue();
        state.position = event.getPosition();
        state.joined = true;
        log.info("[Realtime] 转人工已入队, 坐席组={}, 位次={}, 队列长度={}, uniqueId={}",
                event.getQueue(), event.getPosition(), event.getCount(), event.getUniqueId());
    }

    /** 坐席接听：记录接听坐席标识（转接成功的判定依据） */
    @AmiEvent(AgentConnectEvent.class)
    public void onAgentConnect(AgentConnectEvent event) {
        TransferState state = states.get(event.getUniqueId());
        if (Fc.isNull(state)) {
            return;
        }
        state.agent = Fc.isNotBlank(event.getMemberName()) ? event.getMemberName() : event.getInterface();
        state.waitSeconds = Fc.toInt(event.getHoldTime(), 0);
        state.agentConnected = true;
        log.info("[Realtime] 坐席已接听, 坐席组={}, 坐席={}, 等待={}秒, uniqueId={}",
                event.getQueue(), state.agent, state.waitSeconds, event.getUniqueId());
    }

    /** 呼叫者排队中放弃（多为用户挂断）：仅作过程留痕，通道存活性由挂机事件判定 */
    @AmiEvent(QueueCallerAbandonEvent.class)
    public void onCallerAbandon(QueueCallerAbandonEvent event) {
        TransferState state = states.get(event.getUniqueId());
        if (Fc.isNull(state)) {
            return;
        }
        state.abandoned = true;
        log.info("[Realtime] 呼叫者排队中放弃, 坐席组={}, 等待={}秒, uniqueId={}",
                event.getQueue(), event.getHoldTime(), event.getUniqueId());
    }

    /**
     * 单次转接的事件聚合状态
     * <br/>
     * 由 AMI 线程写入、AGI 线程在排队返回后读取，字段均为 volatile 保证可见性；
     * 写入是单向置位（false→true / null→值），无需额外互斥
     */
    public static class TransferState {

        /** 呼叫者是否已入队 */
        private volatile boolean joined = false;
        /** 坐席是否已接听 */
        private volatile boolean agentConnected = false;
        /** 呼叫者是否在排队中放弃 */
        private volatile boolean abandoned = false;
        /** 实际排入的队列名 */
        private volatile String queue;
        /** 接听坐席标识 */
        private volatile String agent;
        /** 入队时的排队位次 */
        private volatile Integer position;
        /** 事件侧记录的接通前等待秒数 */
        private volatile int waitSeconds = 0;

        /** 呼叫者是否已入队 */
        public boolean isJoined() {
            return joined;
        }

        /** 坐席是否已接听 */
        public boolean isAgentConnected() {
            return agentConnected;
        }

        /** 呼叫者是否在排队中放弃 */
        public boolean isAbandoned() {
            return abandoned;
        }

        /** 实际排入的队列名 */
        public String getQueue() {
            return Fc.toStr(queue);
        }

        /** 接听坐席标识（未接听为空串） */
        public String getAgent() {
            return Fc.toStr(agent);
        }

        /** 入队时的排队位次（未入队为 null） */
        public Integer getPosition() {
            return position;
        }

        /** 事件侧记录的接通前等待秒数 */
        public int getWaitSeconds() {
            return waitSeconds;
        }
    }
}
