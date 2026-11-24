package com.qidiangk.smart.voice.realtime.integration.asterisk;

import lombok.extern.slf4j.Slf4j;
import org.asteriskjava.manager.event.AgentConnectEvent;
import org.asteriskjava.manager.event.QueueCallerAbandonEvent;
import org.asteriskjava.manager.event.QueueCallerJoinEvent;
import com.qidiangk.smart.voice.asterisk.ami.annotation.AmiEvent;
import com.qidiangk.smart.voice.asterisk.ami.annotation.AmiListener;
import com.qidiangk.smart.voice.asterisk.ami.listener.EventAbstractListener;
import top.jpower.core.util.utils.Fc;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * 转人工排队过程跟踪器，按呼叫者通道聚合 AMI 事件供排队返回后判定结果。
 *
 * @author mr.g
 */
@Slf4j
@AmiListener({QueueCallerJoinEvent.class, AgentConnectEvent.class, QueueCallerAbandonEvent.class})
public class QueueTransferListener extends EventAbstractListener {

    /** 进行中的转接跟踪状态（key=呼叫者通道 uniqueid） */
    private final ConcurrentMap<String, TransferState> states = new ConcurrentHashMap<>();

    /** 登记一次转接跟踪，重复登记返回全新状态 */
    public TransferState arm(String uniqueId) {
        TransferState state = new TransferState();
        if (Fc.isNotBlank(uniqueId)) {
            states.put(uniqueId, state);
        }
        return state;
    }

    /** 注销转接跟踪 */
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
