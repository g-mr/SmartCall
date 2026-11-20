package com.qidiangk.smart.voice.realtime.remoteagent.ws;

/**
 * holder 侧一条 Python 控制 WS 连接的抽象（测试缝）。生产由 L7 的 Spring/Tomcat WS 端点适配
 * {@code WebSocketSession} 实现；单测用内存桩验证绑定／epoch 裁决／转发逻辑，<b>无需真实 WS 服务器</b>。
 * <p>
 * customize 下行<b>只有控制帧</b>（JSON 文本）：音频不经 JVM（§6.1 L365），Java 不向 Python 推送 PCM，故无
 * {@code sendBinary}。上行 PCM（Python→Java 留档，§6.4）与 {@code audio.start}/{@code audio.end} 描述符的归档
 * 属 recorder 关注点，二进制帧的落档在 L6/L7 recorder 接线处理，不经本控制绑定层（音频不走中继，§5.2 L335）。
 *
 * @author mr.g
 */
public interface WsConnection {

    /** holder 本地连接标识（用于 ws.bound／ws.bind 精确寻址与日志；不跨节点唯一，配合 holderNode 使用）。 */
    String id();

    /** 连接是否仍打开。 */
    boolean isOpen();

    /** 下发一条控制帧（JSON 文本）给 Python；实现须串行化写入（§6.3 L405）。 */
    void sendText(String json);

    /** 主动关闭连接（附脱敏原因，仅日志用）。 */
    void close(String reason);
}
