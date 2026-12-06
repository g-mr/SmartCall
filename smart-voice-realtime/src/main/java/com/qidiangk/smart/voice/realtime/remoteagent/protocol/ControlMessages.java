package com.qidiangk.smart.voice.realtime.remoteagent.protocol;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

import java.util.List;
import java.util.Map;

/**
 * customize WSS v1 控制消息集，1:1 镜像 {@code smart-voice/smart-voice-agent/apps/control_protocol.py}。
 * <p>
 * 所有消息共享 {@link Envelope} 公共头（{@code protocolVersion/sessionId/generation/epoch/seq/messageId}）并以 {@code type}
 * 判别；每条 Java 类的字段集必须与对应 Python 模型<b>完全一致</b>——Python {@code extra="forbid"} 会拒绝任何多余键，
 * 而“无默认值的 {@code X | None}”字段又必须存在（值可为 null）。序列化含 null（Jackson 默认 ALWAYS），故不得增删字段。
 * <p>
 * <b>多类型类</b>（{@link Speak}/{@link SpeechEvent}/{@link ResponseEvent}/{@link SuspendClose}/{@link ErrorClosed}）对应
 * Python 里 {@code Literal[...]} 多值的单一模型：无参构造置其“主”type，生产者按需 {@code setType(...)} 覆盖为具体值；
 * {@link ControlCodec} 的注册表把每个 type 串都映射到同一类。字段名全部 camelCase，与 Python 一致，无需 {@code @JsonProperty}
 * （唯一例外：{@link BotTranscript#finalFlag} 因 {@code final} 是 Java 关键字而重命名并显式标注）。
 *
 * @author mr.g
 * @see ControlCodec
 */
public final class ControlMessages {

    private ControlMessages() {
    }

    /** 公共信封头；对应 Python {@code Envelope}。{@code type} 判别字段亦挂在此处。 */
    @Data
    @Accessors(chain = true)
    public abstract static class Envelope {
        /** 判别串（如 {@code session.hello}、{@code cmd.speak_text}）。 */
        private String type;
        private int protocolVersion = 1;
        private String sessionId;
        /** 媒体代次（PositiveInt）；转人工恢复递增。 */
        private int generation;
        /** holder 连接代次（PositiveInt）；重连递增，owner 只认最新。 */
        private long epoch;
        /** WS 层每会话每方向单调序号（PositiveInt）。 */
        private long seq;
        private String messageId;
    }

    // ─────────────────────────── 会话生命周期 ───────────────────────────

    /** {@code session.hello}（下行）：承载权威 {@link SessionSnapshot} 与重连令牌。 */
    @Data
    @EqualsAndHashCode(callSuper = true)
    @Accessors(chain = true)
    public static class Hello extends Envelope {
        public Hello() { setType("session.hello"); }
        private SessionSnapshot config;
        private String reconnectToken;
    }

    /** {@code session.resync}（下行）：重连后对齐 FSM/generation/快照/播放/水位/命令结果与上下文。 */
    @Data
    @EqualsAndHashCode(callSuper = true)
    @Accessors(chain = true)
    public static class Resync extends Envelope {
        public Resync() { setType("session.resync"); }
        private String snapshotId;
        /** {@code preparing|conversing|transferring|human|resuming|closing|terminated}。 */
        private String phase;
        private long upSeq;
        private long downSeq;
        private long contextVersion;
        private List<ContextItem> context;
        private List<CommandResult> commands;
        private String playbackResponseId;
        /** {@code hold|release|discard}。 */
        private String playbackGate;
        /** 在途音频段的收包水位（§6.4 L411）：对端据此补发缺块。<b>恒非 null</b>（Python 侧为 {@code tuple}，null 会整帧拒收）。 */
        private List<AudioWatermark> audioWatermarks;
        private String reconnectToken;
    }

    /** {@code session.token}（下行）：轮换/下发重连令牌。 */
    @Data
    @EqualsAndHashCode(callSuper = true)
    @Accessors(chain = true)
    public static class Token extends Envelope {
        public Token() { setType("session.token"); }
        private String reconnectToken;
    }

    /** {@code session.prepared}（上行）：Python 管线预热、连房并启动 AudioSocket 监听。 */
    @Data
    @EqualsAndHashCode(callSuper = true)
    @Accessors(chain = true)
    public static class Prepared extends Envelope {
        public Prepared() { setType("session.prepared"); }
        private String snapshotId;
        private String roomSid;
        private String agentIdentity;
        private String audioSocketUuid;
        private String audioSocketHost;
        private int audioSocketPort;
    }

    /** {@code session.media_ready}（上行）：本代 AudioSocket 连接已认领。 */
    @Data
    @EqualsAndHashCode(callSuper = true)
    @Accessors(chain = true)
    public static class MediaReady extends Envelope {
        public MediaReady() { setType("session.media_ready"); }
        private String snapshotId;
        private String roomSid;
        private String audioSocketUuid;
    }

    /** {@code session.ack}（上行）：消息水位确认。 */
    @Data
    @EqualsAndHashCode(callSuper = true)
    @Accessors(chain = true)
    public static class SessionAck extends Envelope {
        public SessionAck() { setType("session.ack"); }
        private long ackSeq;
    }

    /** {@code command.ack}（上行）：命令受理/完成/失败确认。 */
    @Data
    @EqualsAndHashCode(callSuper = true)
    @Accessors(chain = true)
    public static class CommandAck extends Envelope {
        public CommandAck() { setType("command.ack"); }
        private String commandId;
        /** {@code accepted|completed|failed}。 */
        private String status;
        private String reasonCode;
    }

    /** {@code session.error} / {@code session.closed}（上行）。 */
    @Data
    @EqualsAndHashCode(callSuper = true)
    @Accessors(chain = true)
    public static class ErrorClosed extends Envelope {
        public ErrorClosed() { setType("session.error"); }
        private String reasonCode;
    }

    // ─────────────────────────── 轮次 ───────────────────────────

    /** {@code turn.user_final}（上行）：用户最终转写文本。 */
    @Data
    @EqualsAndHashCode(callSuper = true)
    @Accessors(chain = true)
    public static class UserFinal extends Envelope {
        public UserFinal() { setType("turn.user_final"); }
        private String reqId;
        private String utteranceId;
        private String snapshotId;
        private long inputRevision;
        private String text;
    }

    /** {@code turn.decision}（下行）：owner 对一轮的裁决 {@code pass|claimed|holding}。 */
    @Data
    @EqualsAndHashCode(callSuper = true)
    @Accessors(chain = true)
    public static class TurnDecision extends Envelope {
        public TurnDecision() { setType("turn.decision"); }
        private String reqId;
        private String utteranceId;
        private String snapshotId;
        private String decision;
    }

    /** {@code user.speech_started} / {@code user.speech_stopped} / {@code user.backchannel}（上行）。 */
    @Data
    @EqualsAndHashCode(callSuper = true)
    @Accessors(chain = true)
    public static class SpeechEvent extends Envelope {
        public SpeechEvent() { setType("user.speech_started"); }
        private String utteranceId;
    }

    // ─────────────────────────── 响应 ───────────────────────────

    /** {@code response.created}（上行）：候选/正式响应创建登记。 */
    @Data
    @EqualsAndHashCode(callSuper = true)
    @Accessors(chain = true)
    public static class ResponseCreated extends Envelope {
        public ResponseCreated() { setType("response.created"); }
        private String reqId;
        private String responseId;
        private String utteranceId;
        private String snapshotId;
        private boolean system;
        private String attemptId;
    }

    /** {@code response.accepted}（下行）：正式响应准入确认（携 turnSeq/snapshotId/门控或取消原因）。 */
    @Data
    @EqualsAndHashCode(callSuper = true)
    @Accessors(chain = true)
    public static class ResponseAccepted extends Envelope {
        public ResponseAccepted() { setType("response.accepted"); }
        private String reqId;
        private String responseId;
        private String snapshotId;
        private boolean accepted;
        private long turnSeq;
        /** {@code hold|release|discard}；{@code accepted=false} 时必为 {@code discard}。 */
        private String gate;
        private String reasonCode;
    }

    /** {@code response.done} / {@code playback.started} / {@code playback.finished}（上行）。 */
    @Data
    @EqualsAndHashCode(callSuper = true)
    @Accessors(chain = true)
    public static class ResponseEvent extends Envelope {
        public ResponseEvent() { setType("response.done"); }
        private String responseId;
        private String snapshotId;
        private long turnSeq;
        /** {@code completed|interrupted|failed}。 */
        private String status;
    }

    /** {@code bot.transcript}（上行）：模型输出文本（增量或最终）。 */
    @Data
    @EqualsAndHashCode(callSuper = true)
    @Accessors(chain = true)
    public static class BotTranscript extends Envelope {
        public BotTranscript() { setType("bot.transcript"); }
        private String responseId;
        private String snapshotId;
        private long turnSeq;
        private String text;
        /** JSON 键为 {@code final}（Java 关键字，故字段重命名并显式标注）。 */
        @JsonProperty("final")
        private boolean finalFlag;
    }

    // ─────────────────────────── 工具 ───────────────────────────

    /** {@code function.call}（上行）：SDK 触发工具调用，携实际 arguments（含 KB query）交 owner 授权并执行。 */
    @Data
    @EqualsAndHashCode(callSuper = true)
    @Accessors(chain = true)
    public static class FunctionCall extends Envelope {
        public FunctionCall() { setType("function.call"); }
        private String reqId;
        private String utteranceId;
        private String responseId;
        private String snapshotId;
        private String callId;
        private String name;
        private Map<String, Object> arguments;
    }

    /** {@code cmd.function_result}（下行）：owner 回填工具结果；{@code triggerResponse=false} 存结果但停止本次续答。 */
    @Data
    @EqualsAndHashCode(callSuper = true)
    @Accessors(chain = true)
    public static class FunctionResult extends Envelope {
        public FunctionResult() { setType("cmd.function_result"); }
        private String commandId;
        private String utteranceId;
        private String responseId;
        private String snapshotId;
        private String callId;
        private String output;
        private boolean triggerResponse;
    }

    // ─────────────────────────── 命令 ───────────────────────────

    /** {@code cmd.speak_text} / {@code cmd.speak_instruction} / {@code cmd.start_conversation}（下行）。 */
    @Data
    @EqualsAndHashCode(callSuper = true)
    @Accessors(chain = true)
    public static class Speak extends Envelope {
        public Speak() { setType("cmd.speak_text"); }
        private String commandId;
        /** 由 Java 预分配、Python 原样回呈（response.accepted 按此关联）。 */
        private String responseId;
        private String snapshotId;
        /** 系统播报标记，恒为 true（Python {@code system: Literal[True]}）。 */
        private boolean system = true;
        /** {@code immediate|after_playback}。 */
        private String timing;
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private Boolean allowInterruptions;
        private String text;
    }

    /** {@code cmd.cancel_response}（下行）：取消在途/未发响应；{@code utteranceId} 与 {@code responseId} 至少其一。 */
    @Data
    @EqualsAndHashCode(callSuper = true)
    @Accessors(chain = true)
    public static class CancelResponse extends Envelope {
        public CancelResponse() { setType("cmd.cancel_response"); }
        private String commandId;
        private String snapshotId;
        private String utteranceId;
        private String responseId;
    }

    /** {@code cmd.playback_gate}（下行）：播放门控 {@code hold|release|discard}，携 commandId 与版本防重放。 */
    @Data
    @EqualsAndHashCode(callSuper = true)
    @Accessors(chain = true)
    public static class PlaybackGate extends Envelope {
        public PlaybackGate() { setType("cmd.playback_gate"); }
        private String commandId;
        private String snapshotId;
        private String utteranceId;
        private String responseId;
        private long gateVersion;
        private String gate;
    }

    /** {@code cmd.config_update}（下行）：热替换 instructions/tools；{@code expectedSnapshotId} 作乐观并发守卫。 */
    @Data
    @EqualsAndHashCode(callSuper = true)
    @Accessors(chain = true)
    public static class ConfigUpdate extends Envelope {
        public ConfigUpdate() { setType("cmd.config_update"); }
        private String commandId;
        private String expectedSnapshotId;
        private String snapshotId;
        private String instructions;
        private List<SessionSnapshot.FunctionDefinition> tools;
        /** {@code "auto"|"none"|"required"} 或 {@link SessionSnapshot.FunctionChoice}。 */
        private Object toolChoice;
    }

    /** {@code cmd.suspend} / {@code cmd.close}（下行）。 */
    @Data
    @EqualsAndHashCode(callSuper = true)
    @Accessors(chain = true)
    public static class SuspendClose extends Envelope {
        public SuspendClose() { setType("cmd.suspend"); }
        private String commandId;
        private String reasonCode;
    }

    /** {@code cmd.resume}（下行）：确认式切换回 AI，推进 generation（{@code nextGeneration == generation + 1}）并接管快照。 */
    @Data
    @EqualsAndHashCode(callSuper = true)
    @Accessors(chain = true)
    public static class Resume extends Envelope {
        public Resume() { setType("cmd.resume"); }
        private String commandId;
        private int nextGeneration;
        private String snapshotId;
        /** 已确认上下文版本（账本无内容时为 0）；Python 据此如实记录恢复起点。 */
        private long contextVersion;
        /**
         * 按序回放的已确认上下文（§6.4 L417-418）；<b>恒非 null</b>——Java 序列化含 null，
         * 而 Python 侧该字段是 {@code tuple}，null 会令<b>整帧 resume 被丢弃</b>（新 agent 永远停在暂停态）。
         */
        private List<ContextItem> context = List.of();
    }

    // ─────────────────────────── 上下文与音频段 ───────────────────────────

    /** {@code context.delta}（上行）：可恢复上下文增量（{@code contextVersion == baseVersion + 1}）。 */
    @Data
    @EqualsAndHashCode(callSuper = true)
    @Accessors(chain = true)
    public static class ContextDelta extends Envelope {
        public ContextDelta() { setType("context.delta"); }
        private String reqId;
        private String snapshotId;
        private long baseVersion;
        private long contextVersion;
        private List<ContextItem> items;
    }

    /** {@code audio.start}（上行）：音频段描述符（ PCM 二进制帧随后到达，不经 JVM 转发，仅留档/关联）。 */
    @Data
    @EqualsAndHashCode(callSuper = true)
    @Accessors(chain = true)
    public static class AudioStart extends Envelope {
        public AudioStart() { setType("audio.start"); }
        private long streamId;
        /** {@code user|bot}。 */
        private String direction;
        private String utteranceId;
        private String responseId;
        private long turnSeq;
        private SessionSnapshot.AudioFormat format;
        private long segmentSeq;
    }

    /** {@code audio.end}（上行）：音频段收尾声明（chunk 数/字节数/内容摘要）。 */
    @Data
    @EqualsAndHashCode(callSuper = true)
    @Accessors(chain = true)
    public static class AudioEnd extends Envelope {
        public AudioEnd() { setType("audio.end"); }
        private long streamId;
        private long chunks;
        @JsonProperty("bytes")
        private long byteCount;
        private String sha256;
    }

    // ─────────────────────────── 嵌套值对象 ───────────────────────────

    /** 上下文条目（{@link Resync}/{@link ContextDelta} 内嵌），对应 Python {@code ContextItem}。 */
    @Data
    @Accessors(chain = true)
    public static class ContextItem {
        private String itemId;
        /** {@code user|assistant|tool}。 */
        private String role;
        /** {@code message|function_call|function_result|business_instruction}。 */
        private String kind;
        private String text;
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private Boolean interrupted;
        /** 播报被打断时已生成的全文，{@code text} 仍保留实际播出的部分。 */
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private String generatedText;
        private String callId;
        private String commandId;
        private String responseId;
        private String name;
        private Map<String, Object> arguments;
    }

    /** 命令结果快照（{@link Resync} 内嵌），对应 Python {@code CommandResult}。 */
    @Data
    @Accessors(chain = true)
    public static class CommandResult {
        private String commandId;
        /** {@code accepted|completed|failed}。 */
        private String status;
        private String reasonCode;
    }

    /**
     * 音频流收包水位（{@link Resync} 内嵌），对应 Python {@code AudioWatermark}（§6.4 L411 重连补块对账）。
     * <p>
     * {@code chunks} 是本节点对该 {@code streamId} <b>实收的去重后块数</b>；WS over TCP 保序，故水位之前不可能有空洞，
     * 对端只需补发 {@code chunkSeq >= chunks} 的尾部块。仅对<b>在途未收尾</b>段有意义：{@code audio.end} 一旦到达段即被移除，
     * 此后补来的帧只会被当孤儿丢弃。
     */
    @Data
    @Accessors(chain = true)
    public static class AudioWatermark {
        private long streamId;
        private long chunks;
    }
}
