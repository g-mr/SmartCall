package com.qidiangk.smart.voice.realtime.intercept;

/**
 * 会话收号句柄，拦截器（如工作流收号节点）通过本句柄阻塞接收用户 DTMF 按键。
 * <br/>
 * 端对端厂商经 Java 侧 AudioSocket DTMF 帧收号；customize 经 Python 上行 {@code media.dtmf} 转发收号。
 *
 * @author mr.g
 */
public interface RealtimeDigitReceiver {

	/**
	 * 阻塞收号：累积用户按键直至结束键或超时。
	 * <br/>
	 * 用户新发言（打断）或通话结束时提前返回，避免为已被打断的轮次空等。
	 *
	 * @param endKey    结束键（如 {@code #}）；为空表示首个按键即返回
	 * @param timeoutMs 超时（毫秒），非正数表示不超时
	 * @return 收到的按键串（不含结束键），未收到/被打断/超时返回 null
	 */
	String receive(String endKey, long timeoutMs);
}
