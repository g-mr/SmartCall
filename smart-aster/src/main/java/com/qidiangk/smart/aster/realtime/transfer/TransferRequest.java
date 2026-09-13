package com.qidiangk.smart.aster.realtime.transfer;

/**
 * 转人工请求（会话控制线程投递，AGI 主线程消费）
 * <br/>
 * 投递与执行分离的原因：排队必须由 {@code Queue()} 应用在持有通道的 AGI 线程上执行
 * （呼叫者入队只能由拨号计划应用完成，不存在把通道塞进队列的 AMI 动作），
 * 而技能触发经会话控制线程投递请求、再由信号队列移交 AGI 主线程执行，两者不可混用。
 *
 * @param queueName 目标坐席组名（queues.conf 中的队列名）
 * @param ringTime  排队超时秒数，对应 {@code Queue()} 的 timeout 参数：到点即退出排队返回调用方，
 *                  非正数视为未配置并按 {@link #DEFAULT_TIMEOUT_SECONDS} 兜底
 *                  （timeout 为 0 时 {@code Queue()} 永不超时，会把用户无限期挂在排队音乐上）
 * @author mr.g
 */
public record TransferRequest(String queueName, int ringTime) {

    /** 排队超时兜底（秒） */
    private static final int DEFAULT_TIMEOUT_SECONDS = 30;

    public TransferRequest {
        ringTime = ringTime > 0 ? ringTime : DEFAULT_TIMEOUT_SECONDS;
    }
}
