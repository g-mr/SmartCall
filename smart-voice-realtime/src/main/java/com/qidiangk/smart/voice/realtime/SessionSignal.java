package com.qidiangk.smart.voice.realtime;

/**
 * 会话生命周期信号（主循环单入口分派）
 * <br/>
 * 由会话内部各事件源投递、AGI 主线程单一消费；基于阻塞队列，支持重复投递，转人工回切后可直接重新进入等待
 *
 * @author mr.g
 */
public enum SessionSignal {

    /** 会话应终止：模型连接关闭 / 出错 / 挂机后模型关闭 */
    OVER,

    /** 技能触发转人工：主循环取出排队请求并在 AGI 线程执行 Queue() */
    TRANSFER,

    /** 保留媒体流，在 AGI 线程重建模型连接 */
    RECONNECT
}
