package com.qidiangk.smart.voice.realtime.remoteagent.ws;

import com.qidiangk.smart.voice.realtime.remoteagent.protocol.ControlMessages;

/**
 * owner 侧每会话控制事件监听器（由 L6 {@code CustomizeRealtimeSession} 实现）。{@link CustomizeWsBinder} 完成
 * bootstrap 验签、epoch 权威裁决与中继转发后，把<b>已裁决、已解码</b>的控制事件回调给本监听器，使会话 FSM 只关注业务、
 * 不接触 WS／中继／令牌细节。
 * <p>
 * 所有回调均在 owner 节点触发（X==Z 时与 holder 同进程）。binder 已丢弃陈旧 epoch 的上行帧（§6.3 L402），
 * 故监听器只需按 responseId／commandId 幂等处理，无需再校验 epoch 归属。
 *
 * @author mr.g
 */
public interface WsInboundListener {

    /**
     * holder 绑定成功且 owner 已裁定 epoch（§6.2 L382）。会话据此下发 {@code session.hello}（经 binder 的下行通道）。
     * 重连（新 epoch）同样触发本回调，会话据 {@code epoch} 判断是首次绑定还是重连，决定发 hello 还是 resync。
     *
     * @param epoch  owner 裁定的权威 epoch（严格递增；首次绑定为 1）
     * @param fresh  {@code true}=bootstrap 首次绑定；{@code false}=reconnect 令牌重连
     */
    void onWsBound(long epoch, boolean fresh);

    /**
     * 收到一条 Python 上行控制帧（已解码、epoch 已裁决为当前）。会话按 {@code frame.getType()} 分派 FSM。
     * 解码失败或陈旧 epoch 的帧已被 binder 丢弃，不会到达此处。
     */
    void onControlFrame(ControlMessages.Envelope frame);

    /**
     * 收到一帧上行 PCM（段描述符 {@code audio.start} 另行经 {@link #onControlFrame} 到达，§6.4 L409）。
     * <b>仅 holder==owner（X==Z）时可达</b>：音频绝不进中继（§5.2 L335，至多一次投递对音频不可恢复），
     * 跨节点时本回调不触发，归档由 {@code audio.end} 对账失败如实标记缺口而不伪造 PCM（§6.4 L414）。
     * <p>
     * default 空实现：不接归档的监听器（含纯逻辑测试桩）无需覆写。
     *
     * @param streamId 音频流标识（会话内不复用；user／bot 各自独立流）
     * @param chunkSeq 段内块序号（0 起，重连补发时可能重复）
     * @param pcm      小端 s16le 样本（已由 binder 按帧头长度校验）
     */
    default void onPcmFrame(long streamId, long chunkSeq, byte[] pcm) {
    }

    /**
     * Python 控制 WS 关闭（holder 上报 {@code ws.close}）。会话据恢复策略决定进入有界重连窗口还是收尾（§6.3 L402／§7.4 L488）；
     * <b>控制断连不等于挂机</b>——是否终结由会话按 caller 存活与配置判定。
     */
    void onWsClosed();
}
