package com.qidiangk.smart.voice.asterisk.agi.fastagi.support;

import cn.hutool.cache.CacheUtil;
import cn.hutool.cache.impl.LRUCache;
import cn.hutool.core.thread.ThreadUtil;
import org.asteriskjava.manager.event.*;
import com.qidiangk.smart.voice.asterisk.ami.annotation.AmiListener;
import com.qidiangk.smart.voice.asterisk.ami.listener.EventAbstractListener;
import top.jpower.core.util.utils.Fc;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 监控AGI程序的通道是否挂断了
 *
 * HangupEvent: 完全挂断通知，AGI程序必须结束
 * HangupRequestEvent: 挂断立即通知，AGI程序还没有结束
 */
@AmiListener({HangupEvent.class, HangupRequestEvent.class, SoftHangupRequestEvent.class})
public class AgiHangupEventManager extends EventAbstractListener {

    /**
     * 存储agi是否挂断标识，缓存一个小时，一个小时以后自动清除
     *
     * key: uniqueId
     * value: 是否挂断
     */
    private static final LRUCache<String, Boolean> AGI_HANGUP_CACHE = CacheUtil.newLRUCache(1000, 1000 * 60 * 60L);

    /**
     * 挂机事件回调注册表：AMI 挂机事件到达即异步触发，取代轮询延迟
     *
     * key: uniqueId
     * value: 挂机时执行的动作
     */
    private static final Map<String, Runnable> HANGUP_CALLBACKS = new ConcurrentHashMap<>();


    /**
     * 是否挂断
     *
     * 如果缓存中有，则返回缓存中的值；如果缓存中没有，则返回true
     */
    public boolean isAgiHangup(String uniqueId){
        return Fc.toBoolean(AGI_HANGUP_CACHE.get(uniqueId), Boolean.TRUE);
    }

    public void addAgi(String uniqueId){
        AGI_HANGUP_CACHE.put(uniqueId, Boolean.FALSE);
    }

    public void removeAgi(String uniqueId) {
        AGI_HANGUP_CACHE.remove(uniqueId);
    }

    /**
     * 注册挂机回调：AMI 挂机事件到达即异步触发，免去轮询延迟
     * <br />
     * 若注册时通道已挂断（挂机事件先于注册到达），回调会立即补触发一次
     *
     * @param uniqueId 通道唯一标识
     * @param callback 挂机时执行的动作（内部保证至多触发一次）
     */
    public void registerHangupCallback(String uniqueId, Runnable callback) {
        if (Fc.isBlank(uniqueId) || Fc.isNull(callback)) {
            return;
        }
        HANGUP_CALLBACKS.put(uniqueId, callback);
        if (isAgiHangup(uniqueId)) {
            fireHangupCallback(uniqueId);
        }
    }

    /**
     * 注销挂机回调（通话收尾后调用，避免注册表残留）
     *
     * @param uniqueId 通道唯一标识
     */
    public void unregisterHangupCallback(String uniqueId) {
        if (Fc.isNotBlank(uniqueId)) {
            HANGUP_CALLBACKS.remove(uniqueId);
        }
    }

    @Override
    public void onManagerEvent(ManagerEvent event) {
        AbstractChannelEvent hangupEvent = (AbstractChannelEvent) event;
        if (AGI_HANGUP_CACHE.containsKey(hangupEvent.getUniqueId())){
            AGI_HANGUP_CACHE.put(hangupEvent.getUniqueId(), Boolean.TRUE);
            fireHangupCallback(hangupEvent.getUniqueId());
        }
    }

    /**
     * 触发挂机回调
     * <br />
     * remove 而非 get：保证同一通道至多触发一次（HangupRequest/Hangup/SoftHangup 多事件命中）；
     * 异步执行：本方法运行在 AMI 事件分发线程上（所有 listener 串行 forEach），
     * 同步执行会阻塞整个 JVM 所有通道的 AMI 事件处理
     */
    private void fireHangupCallback(String uniqueId) {
        Runnable callback = HANGUP_CALLBACKS.remove(uniqueId);
        if (Fc.isNull(callback)) {
            return;
        }
        ThreadUtil.execAsync(callback);
    }

}
