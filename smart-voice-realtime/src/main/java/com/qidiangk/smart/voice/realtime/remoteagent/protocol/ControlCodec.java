package com.qidiangk.smart.voice.realtime.remoteagent.protocol;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.qidiangk.smart.voice.realtime.remoteagent.protocol.ControlMessages.Envelope;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * customize WSS v1 控制帧编解码 + PCM 二进制帧编解码，镜像 {@code control_protocol.py} 的
 * {@code parse_control_message}/{@code encode_pcm_frame}/{@code decode_pcm_frame}。
 * <p>
 * <b>判别</b>：以显式 {@code type} 串→类注册表路由（{@link #TYPES}），而非 Jackson {@code @JsonSubTypes}——因多个 type
 * 串映射到同一类（{@code cmd.speak_text}/{@code speak_instruction}/{@code start_conversation}→{@link ControlMessages.Speak}），
 * 且发送时的具体 type 由消息实例自带字段决定，显式注册表最简单且无歧义。
 * <p>
 * <b>信任边界</b>：{@code decode} 对未知类型、非对象、超限、非法 JSON 一律抛 {@link DecodeException}，异常只暴露错误码，
 * <b>不回显原始输入或未知字段名</b>（与 Python {@code validation_issues} 一致，防止把不可信内容拼进日志/异常）。
 * 反序列化关闭 {@code FAIL_ON_UNKNOWN_PROPERTIES}：Python 侧可能新增字段，Java 消费端应容忍而非中断整通。
 *
 * @author mr.g
 */
public final class ControlCodec {

    /** 单条控制帧上限（1 MiB），对齐 Python {@code MAX_CONTROL_BYTES}。 */
    public static final int MAX_CONTROL_BYTES = 1024 * 1024;
    /** 单帧 PCM payload 上限（16 KiB），对齐 Python {@code MAX_PCM_BYTES}。 */
    public static final int MAX_PCM_BYTES = 16 * 1024;
    /** PCM 帧头长度：{@code >QII} = uint64 streamId + uint32 chunkSeq + uint32 length = 16 字节。 */
    private static final int PCM_HEADER_SIZE = Long.BYTES + Integer.BYTES + Integer.BYTES;

    // 多类型类的“非默认” type 常量（各消息无参构造置其主 type，生产者用这些常量覆盖）。
    public static final String TYPE_SPEAK_INSTRUCTION = "cmd.speak_instruction";
    public static final String TYPE_START_CONVERSATION = "cmd.start_conversation";
    public static final String TYPE_SPEECH_STOPPED = "user.speech_stopped";
    public static final String TYPE_BACKCHANNEL = "user.backchannel";
    public static final String TYPE_PLAYBACK_STARTED = "playback.started";
    public static final String TYPE_PLAYBACK_FINISHED = "playback.finished";
    public static final String TYPE_CLOSE = "cmd.close";
    public static final String TYPE_SESSION_CLOSED = "session.closed";

    // 各消息“主” type 常量（无参构造即置此值）：供消费者（L6 会话 FSM 分派）按编译期常量 switch，杜绝散落魔法串。
    public static final String TYPE_SESSION_PREPARED = "session.prepared";
    public static final String TYPE_SESSION_MEDIA_READY = "session.media_ready";
    /** 命令受理／完成／失败确认（上行）：owner 据此维护 resync 回放的命令结果账本（§6.3 L404）。 */
    public static final String TYPE_COMMAND_ACK = "command.ack";
    public static final String TYPE_USER_FINAL = "turn.user_final";
    public static final String TYPE_SPEECH_STARTED = "user.speech_started";
    public static final String TYPE_RESPONSE_CREATED = "response.created";
    public static final String TYPE_RESPONSE_DONE = "response.done";
    public static final String TYPE_BOT_TRANSCRIPT = "bot.transcript";
    public static final String TYPE_FUNCTION_CALL = "function.call";
    public static final String TYPE_SESSION_ERROR = "session.error";
    public static final String TYPE_SPEAK_TEXT = "cmd.speak_text";
    // §6.4 轮次 PCM 归档：段描述符（audio.start）先行，随后二进制 PCM 帧，段末 audio.end 声明块数/字节数/摘要供对账。
    public static final String TYPE_AUDIO_START = "audio.start";
    public static final String TYPE_AUDIO_END = "audio.end";
    /** 可恢复上下文增量（上行）：owner 据此维护跨代次上下文账本并在 cmd.resume 回放（§6.4 L417）。 */
    public static final String TYPE_CONTEXT_DELTA = "context.delta";

    private static final ObjectMapper MAPPER = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    private static final Map<String, Class<? extends Envelope>> TYPES = new HashMap<>();

    static {
        TYPES.put("session.hello", ControlMessages.Hello.class);
        TYPES.put("session.resync", ControlMessages.Resync.class);
        TYPES.put("session.token", ControlMessages.Token.class);
        TYPES.put(TYPE_SESSION_PREPARED, ControlMessages.Prepared.class);
        TYPES.put(TYPE_SESSION_MEDIA_READY, ControlMessages.MediaReady.class);
        TYPES.put("session.ack", ControlMessages.SessionAck.class);
        TYPES.put(TYPE_COMMAND_ACK, ControlMessages.CommandAck.class);
        TYPES.put(TYPE_USER_FINAL, ControlMessages.UserFinal.class);
        TYPES.put("turn.decision", ControlMessages.TurnDecision.class);
        TYPES.put(TYPE_SPEECH_STARTED, ControlMessages.SpeechEvent.class);
        TYPES.put(TYPE_SPEECH_STOPPED, ControlMessages.SpeechEvent.class);
        TYPES.put(TYPE_BACKCHANNEL, ControlMessages.SpeechEvent.class);
        TYPES.put(TYPE_RESPONSE_CREATED, ControlMessages.ResponseCreated.class);
        TYPES.put("response.accepted", ControlMessages.ResponseAccepted.class);
        TYPES.put(TYPE_RESPONSE_DONE, ControlMessages.ResponseEvent.class);
        TYPES.put(TYPE_PLAYBACK_STARTED, ControlMessages.ResponseEvent.class);
        TYPES.put(TYPE_PLAYBACK_FINISHED, ControlMessages.ResponseEvent.class);
        TYPES.put(TYPE_BOT_TRANSCRIPT, ControlMessages.BotTranscript.class);
        TYPES.put(TYPE_FUNCTION_CALL, ControlMessages.FunctionCall.class);
        TYPES.put("cmd.function_result", ControlMessages.FunctionResult.class);
        TYPES.put(TYPE_SPEAK_TEXT, ControlMessages.Speak.class);
        TYPES.put(TYPE_SPEAK_INSTRUCTION, ControlMessages.Speak.class);
        TYPES.put(TYPE_START_CONVERSATION, ControlMessages.Speak.class);
        TYPES.put("cmd.cancel_response", ControlMessages.CancelResponse.class);
        TYPES.put("cmd.playback_gate", ControlMessages.PlaybackGate.class);
        TYPES.put("cmd.config_update", ControlMessages.ConfigUpdate.class);
        TYPES.put("cmd.suspend", ControlMessages.SuspendClose.class);
        TYPES.put(TYPE_CLOSE, ControlMessages.SuspendClose.class);
        TYPES.put("cmd.resume", ControlMessages.Resume.class);
        TYPES.put(TYPE_CONTEXT_DELTA, ControlMessages.ContextDelta.class);
        TYPES.put(TYPE_SESSION_ERROR, ControlMessages.ErrorClosed.class);
        TYPES.put(TYPE_SESSION_CLOSED, ControlMessages.ErrorClosed.class);
        TYPES.put(TYPE_AUDIO_START, ControlMessages.AudioStart.class);
        TYPES.put(TYPE_AUDIO_END, ControlMessages.AudioEnd.class);
    }

    private ControlCodec() {
    }

    /** 序列化控制消息为 JSON（含 null 字段，与 Python 必填性一致）；超过 {@link #MAX_CONTROL_BYTES} 抛异常。 */
    public static String encode(Envelope msg) {
        if (msg == null) {
            throw new IllegalArgumentException("control message required");
        }
        String json;
        try {
            json = MAPPER.writeValueAsString(msg);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("control encode failed: type=" + msg.getType(), e);
        }
        if (json.getBytes(StandardCharsets.UTF_8).length > MAX_CONTROL_BYTES) {
            throw new IllegalStateException("control message too large: type=" + msg.getType());
        }
        return json;
    }

    /**
     * 反序列化控制消息：按 {@code type} 路由到具体子类。
     *
     * @throws DecodeException 非法 JSON、非对象、未知/缺失 type、超限或字段解析失败（不回显原始输入）
     */
    public static Envelope decode(String json) {
        if (json == null || json.getBytes(StandardCharsets.UTF_8).length > MAX_CONTROL_BYTES) {
            throw new DecodeException(json == null ? "message.invalid_json" : "message.too_large");
        }
        JsonNode node;
        try {
            node = MAPPER.readTree(json);
        } catch (JsonProcessingException e) {
            throw new DecodeException("message.invalid_json");
        }
        if (node == null || !node.isObject()) {
            throw new DecodeException("message.invalid_json");
        }
        JsonNode typeNode = node.get("type");
        String type = (typeNode != null && typeNode.isTextual()) ? typeNode.asText() : null;
        Class<? extends Envelope> cls = (type == null) ? null : TYPES.get(type);
        if (cls == null) {
            throw new DecodeException("message.unknown_type");
        }
        try {
            return MAPPER.treeToValue(node, cls);
        } catch (JsonProcessingException e) {
            throw new DecodeException("message.decode_failed");
        }
    }

    /** 该 {@code type} 是否为已注册控制消息（供 WS binder 快速判定，不构造对象）。 */
    public static boolean isKnownType(String type) {
        return type != null && TYPES.containsKey(type);
    }

    /**
     * 编码 PCM 二进制帧：16 字节大端头（{@code streamId:uint64 / chunkSeq:uint32 / length:uint32}）+ 小端 PCM 样本。
     * 对齐 Python {@code encode_pcm_frame} 的校验（streamId&gt;0、0≤chunkSeq&lt;2^32、0&lt;len≤16KiB、偶数字节）。
     */
    public static byte[] encodePcmFrame(long streamId, long chunkSeq, byte[] pcm) {
        int len = (pcm == null) ? 0 : pcm.length;
        if (streamId <= 0L || chunkSeq < 0L || chunkSeq > 0xFFFFFFFFL
                || len <= 0 || len > MAX_PCM_BYTES || (len & 1) != 0) {
            throw new IllegalArgumentException("pcm.invalid_frame");
        }
        ByteBuffer buf = ByteBuffer.allocate(PCM_HEADER_SIZE + len).order(ByteOrder.BIG_ENDIAN);
        buf.putLong(streamId);
        buf.putInt((int) chunkSeq);
        buf.putInt(len);
        buf.put(pcm);
        return buf.array();
    }

    /**
     * 解码 PCM 二进制帧，校验长度与头一致性（对齐 Python {@code decode_pcm_frame}）。
     *
     * @throws IllegalArgumentException 帧长非法或与头声明不符
     */
    public static PcmFrame decodePcmFrame(byte[] data) {
        if (data == null || data.length <= PCM_HEADER_SIZE || data.length > PCM_HEADER_SIZE + MAX_PCM_BYTES) {
            throw new IllegalArgumentException("pcm.invalid_frame_length");
        }
        ByteBuffer buf = ByteBuffer.wrap(data).order(ByteOrder.BIG_ENDIAN);
        long streamId = buf.getLong();
        long chunkSeq = buf.getInt() & 0xFFFFFFFFL; // 无符号 32 位
        int size = buf.getInt();
        if (streamId == 0L || size < 0 || (size & 1) != 0 || size != data.length - PCM_HEADER_SIZE) {
            throw new IllegalArgumentException("pcm.invalid_frame_header");
        }
        byte[] pcm = new byte[size];
        buf.get(pcm);
        return new PcmFrame(streamId, chunkSeq, pcm);
    }

    /** 解码后的 PCM 帧（{@code chunkSeq} 以 long 承载无符号 32 位值）。 */
    public record PcmFrame(long streamId, long chunkSeq, byte[] pcm) {
    }

    /** 控制帧解码失败（信任边界）；只携带错误码，不含原始输入。 */
    public static class DecodeException extends RuntimeException {
        public DecodeException(String code) {
            super(code);
        }
    }
}
