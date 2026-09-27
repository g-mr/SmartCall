package com.qidiangk.smart.aster.realtime.transfer;

/**
 * 转人工请求（会话控制线程投递，AGI 主线程消费）
 * <br>
 * 投递与执行分离的原因：转接必须由拨号计划应用（{@code Queue()} 排队 / {@code Dial()} 直呼分机）在持有通道的
 * AGI 线程上执行——呼叫者入队或直接桥接只能由拨号计划应用完成，且 AGI 命令通道互斥，不存在把通道塞进队列/
 * 桥接的分机 AMI 动作。技能/外部触发经会话控制线程投递请求、再由信号队列移交 AGI 主线程执行，两者不可混用。
 * <br>
 * 两种互斥模式：
 * <ul>
 *   <li><b>队列排队</b>（{@code queueName} 非空）：{@code Queue()} 入队，由坐席组分配接听；</li>
 *   <li><b>直呼分机</b>（{@code dialEndpoint} 非空）：{@code Dial(PJSIP/{dialEndpoint})} 直接桥接指定坐席分机，不经队列。</li>
 * </ul>
 *
 * @param queueName    目标坐席组名（queues.conf 中的队列名），直呼分机模式为 {@code null}
 * @param ringTime     排队/振铃超时秒数，对应 {@code Queue()}/{@code Dial()} 的 timeout 参数：到点即退出返回调用方，
 *                     非正数视为未配置并按 {@link #DEFAULT_TIMEOUT_SECONDS} 兜底
 *                     （timeout 为 0 时 {@code Queue()} 永不超时，会把用户无限期挂在排队音乐上）
 * @param dialEndpoint 直呼的目标坐席分机端点ID（PJSIP endpoint），队列模式为 {@code null}
 * @param resumeAfter  转接结束后是否回切 AI 客服：true=回切继续服务；false=转接结束即挂断整通电话
 * @author mr.g
 */
public record TransferRequest(String queueName, int ringTime, String dialEndpoint, boolean resumeAfter) {

    /** 排队/振铃超时兜底（秒） */
    private static final int DEFAULT_TIMEOUT_SECONDS = 30;

    public TransferRequest {
        ringTime = ringTime > 0 ? ringTime : DEFAULT_TIMEOUT_SECONDS;
    }

    /** 队列转接请求：呼叫者入队由 {@code Queue()} 完成 */
    public TransferRequest(String queueName, int ringTime) {
        this(queueName, ringTime, null, true);
    }

    /** 直呼分机转接请求：{@code Dial()} 直接桥接指定坐席分机，不经队列 */
    public static TransferRequest toEndpoint(String dialEndpoint, int ringTime, boolean resumeAfter) {
        return new TransferRequest(null, ringTime, dialEndpoint, resumeAfter);
    }

    /** 是否为直呼分机模式（否则为队列排队模式） */
    public boolean isDirectDial() {
        return dialEndpoint != null && !dialEndpoint.isBlank();
    }

    /** 转接目标描述（日志/留痕用）：直呼分机返回分机号，队列返回队列名 */
    public String target() {
        return isDirectDial() ? dialEndpoint : queueName;
    }
}
