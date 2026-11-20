package com.qidiangk.smart.voice.asterisk.agi.fastagi;

import cn.hutool.core.annotation.AnnotationUtil;
import cn.hutool.core.thread.ThreadUtil;
import cn.hutool.core.util.ReflectUtil;
import lombok.extern.slf4j.Slf4j;
import org.asteriskjava.fastagi.AgiChannel;
import org.asteriskjava.fastagi.AgiRequest;
import org.asteriskjava.fastagi.AgiScript;
import com.qidiangk.smart.voice.asterisk.agi.annotation.Agi;
import com.qidiangk.smart.voice.asterisk.agi.fastagi.support.AgiSupport;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * AGI抽象脚本
 *
 * @author mr.g
 */
@Slf4j
public abstract class AgiAbstractScript implements AgiScript {

    /**
     * 挂机兜底轮询间隔（毫秒）
     * <br />
     * 主路径为 AMI 事件驱动（毫秒级），本轮询仅用于事件丢失（AMI 断连/未订阅）时兜底收尾，
     * 故频率可远低于原先的 1 秒
     */
    private static final long HANGUP_POLL_FALLBACK_MS = 5000L;

    public void service(final AgiRequest request, final AgiChannel channel) {
        // 实例化AgiSupport
        Agi agi = AnnotationUtil.getAnnotation(this.getClass(), Agi.class);
        AgiSupport agiSupport = ReflectUtil.newInstance(agi.support(),
                channel, request, Thread.currentThread());

        // 挂机处理幂等化：事件回调与兜底轮询可能同时命中同一挂机
        final AtomicBoolean hangupHandled = new AtomicBoolean(false);
        final Runnable onHangup = () -> {
            if (!hangupHandled.compareAndSet(false, true)) {
                return;
            }
            try {
                hangup(agiSupport);
            } finally {
                // 挂断后0.5秒清除
                ThreadUtil.sleep(500);
                agiSupport.clear();
            }
        };

        Thread poller = null;
        try {
            // 主路径：AMI 挂机事件到达即毫秒级触发（原先依赖固定 1 秒轮询，最坏延迟 1 秒）
            agiSupport.registerHangupCallback(onHangup);

            // 兜底轮询：事件丢失（AMI 断连/未订阅）时仍能收尾，频率远低于主路径
            poller = Thread.ofVirtual().name("agi-hangup-poller").start(() -> {
                while (!hangupHandled.get() && !Thread.currentThread().isInterrupted()) {
                    if (agiSupport.isHangup()) {
                        onHangup.run();
                        break;
                    }
                    try {
                        Thread.sleep(HANGUP_POLL_FALLBACK_MS);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            });
            service(agiSupport);
        } finally {
            hangupHandled.set(true);
            if (poller != null) {
                poller.interrupt();
            }
            agiSupport.clear();
        }
    }

    /**
     * 电话挂断
     */
    public abstract void hangup(final AgiSupport agiSupport);

    /**
     * 实现服务
     * @param agiSupport AGI支持
     */
    public abstract void service(final AgiSupport agiSupport);

}
