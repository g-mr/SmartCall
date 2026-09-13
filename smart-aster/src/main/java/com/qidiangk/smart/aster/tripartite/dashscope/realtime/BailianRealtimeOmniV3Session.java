package com.qidiangk.smart.aster.tripartite.dashscope.realtime;

import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import com.alibaba.dashscope.audio.omni.OmniRealtimeCallback;
import com.alibaba.dashscope.audio.omni.OmniRealtimeConversation;
import com.alibaba.dashscope.audio.omni.OmniRealtimeParam;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.qidiangk.smart.aster.realtime.function.FunctionCallRequest;
import com.qidiangk.smart.aster.realtime.model.RealtimeModelSession;
import com.qidiangk.smart.aster.realtime.model.RealtimeSessionConfig;
import com.qidiangk.smart.aster.realtime.model.RealtimeSessionListener;
import lombok.extern.slf4j.Slf4j;
import top.jpower.core.util.utils.Fc;

import java.util.Base64;

/**
 * 阿里云百炼 Omni V3 协议端对端实时语音会话
 * <p>
 * 协议特征：固定 16kHz 输入 / 24kHz 输出，上行音频 2 倍升采样，
 * 文本注入通过 response.create.instructions 实现，仅支持 server_vad。
 *
 * @author mr.g
 * @see BailianRealtimeOmniV3Adapter
 */
@Slf4j
public class BailianRealtimeOmniV3Session implements RealtimeModelSession {

    /** 轮次检测：声学 VAD */
    private static final String TURN_SERVER_VAD = "server_vad";

    // ─────────────────────────── 实例字段 ───────────────────────────

    private final BailianRealtimeOmniV3Adapter adapter;
    private final RealtimeSessionConfig config;
    private final RealtimeSessionListener listener;
    private final OmniRealtimeConversation conversation;

    /** 服务端是否存在活跃响应 */
    private volatile boolean responseActive = false;

    /** VAD 自动应答在途（speech_stopped → response.created 区间） */
    private volatile boolean autoResponsePending = false;

    /** 取消在途（response.cancel → response.done 区间），此窗口内注入会被丢弃 */
    private volatile boolean cancelInFlight = false;

    /**
     * 本地 response.create 已下发、服务端 response.created 尚未回（在途窗口）。
     * 服务端同一时刻只允许一轮响应在途，此窗口内再次 create 会被拒（Cannot create response while
     * another response is in progress）并导致整通电话终止，故必须与 responseActive 同等视为“忙”。
     */
    private volatile boolean createInFlight = false;

    /** 暂缓的注入文本 */
    private volatile String pendingInjectText = null;

    /**
     * 待补发的 response.create：会话项（工具调用结果）已入会话或 create 被服务端拒绝，
     * 只等服务端空闲后触发应答，冲刷时优先于 {@link #pendingInjectText}。
     */
    private volatile boolean pendingResponseCreate = false;

    /** 连接关闭标志 */
    private volatile boolean closed = false;

    // ─────────────────────────── 构造器 ───────────────────────────

    public BailianRealtimeOmniV3Session(BailianRealtimeOmniV3Adapter adapter, RealtimeSessionConfig config, RealtimeSessionListener listener) {
        this.adapter = adapter;
        this.config = config;
        this.listener = listener;

        // 自定义 WebSocket 地址覆盖 SDK 全局 URL
        if (Fc.isNotBlank(config.getUrl())) {
            OmniRealtimeParam.baseWebsocketApiUrl = config.getUrl();
            log.info("[Bailian-OmniV3] 使用自定义 WebSocket 地址: {}", config.getUrl());
        }

        OmniRealtimeParam param = OmniRealtimeParam.builder()
                .model(config.getModel())
                .apikey(config.getApiKey())
                .url(Fc.isNotBlank(config.getUrl()) ? config.getUrl() : null)
                .build();

        this.conversation = new OmniRealtimeConversation(param, new OmniRealtimeCallback() {
            @Override
            public void onOpen() {
                log.debug("[Bailian-OmniV3] WebSocket 已连接");
            }

            @Override
            public void onEvent(JsonObject message) {
                dispatch(message);
            }

            @Override
            public void onClose(int code, String reason) {
                log.info("[Bailian-OmniV3] 连接关闭: code={}, reason={}", code, reason);
                closed = true;
                listener.onClosed(code, reason);
            }
        });
    }

    // ─────────────────────────── RealtimeModelSession 实现 ───────────────────────────

    /** 建立连接并下发会话配置 */
    @Override
    public void connect() throws Exception {
        conversation.connect();
        conversation.sendRaw(sessionUpdateJson().toString());
        log.info("[Bailian-OmniV3] 连接成功, model={}, voice={}, tools={}",
                config.getModel(), config.getVoice(), config.hasTools() ? config.getTools().size() : 0);
    }

    /** 上行用户音频：8kHz PCM 2 倍升采样至 16kHz */
    @Override
    public void appendAudio(byte[] pcm) {
        if (closed || Fc.isNull(pcm) || pcm.length == 0) {
            return;
        }
        try {
            byte[] data = upsample2x(pcm);
            conversation.appendAudio(Base64.getEncoder().encodeToString(data));
        } catch (Exception e) {
            log.debug("[Bailian-OmniV3] 上行音频发送忽略异常(连接可能正在拆除): {}", e.getMessage());
        }
    }

    /**
     * 取消当前生成（打断）：仅当有活跃响应或 VAD 自动应答在途时下发。
     * <p>
     * 故意不把 {@link #createInFlight}（本地 create 未获确认）纳入取消条件：该窗口内的响应均由本地主动发起
     * （技能播报 / 工具结果触发），编排层此时的取消往往是上一轮的陈旧意图，误取消会直接吃掉本轮播报；
     * 真正需要取消的服务端 VAD 自动应答已由 {@link #autoResponsePending} 覆盖。
     */
    @Override
    public void cancelResponse() {
        if (closed) {
            return;
        }
        if (cancelInFlight) {
            return;
        }
        if (!responseActive && !autoResponsePending) {
            log.debug("[Bailian-OmniV3] 跳过 response.cancel: 服务端无活跃响应, model={}", config.getModel());
            return;
        }
        try {
            conversation.cancelResponse();
            autoResponsePending = false;
            cancelInFlight = true;
            log.debug("[Bailian-OmniV3] 已发送 response.cancel 打断当前生成, model={}", config.getModel());
        } catch (Exception e) {
            log.debug("[Bailian-OmniV3] 取消响应忽略异常: {}", e.getMessage());
        }
    }

    /** 回传工具调用执行结果（服务端忙则仅入会话项，response.create 待空闲补发） */
    @Override
    public void submitFunctionResult(String callId, String outputJson, boolean triggerResponse) {
        if (closed) {
            return;
        }
        try {
            JSONObject item = new JSONObject()
                    .set("type", "conversation.item.create")
                    .set("item", new JSONObject()
                            .set("type", "function_call_output")
                            .set("call_id", callId)
                            .set("output", outputJson));
            conversation.sendRaw(item.toString());
            if (triggerResponse) {
                // 工具结果所属响应的 response.done 可能尚未抵达：结果已入会话，仅登记待触发，空闲后补发 create
                if (responsePending()) {
                    pendingResponseCreate = true;
                    log.info("[Bailian-OmniV3] 服务端响应在途, 工具结果已入会话, response.create 待空闲后补发, callId={}", callId);
                } else {
                    sendResponseCreate(null);
                }
            }
            log.info("[Bailian-OmniV3] 工具调用结果已回传, callId={}, 触发模型应答={}", callId, triggerResponse);
        } catch (Exception e) {
            log.error("[Bailian-OmniV3] 工具调用结果回传失败, callId={}==>>{}", callId, e.getMessage());
        }
    }

    /** 推送文本给模型朗读：通过 response.create.instructions 注入 */
    @Override
    public void speakText(String text) {
        if (closed || Fc.isBlank(text)) {
            return;
        }
        try {
            String instruction = "系统播报：请一字不差地朗读以下文字给用户，不要回答、添加、修改或省略任何内容：" + text;
            boolean deferred = sendTextAndRespond(instruction);
            if (deferred) {
                log.info("[Bailian-OmniV3] 服务端响应在途, 文本已暂缓注入待空闲后冲刷, text={}", text);
            } else {
                log.info("[Bailian-OmniV3] 已推送文本给模型朗读, text={}", text);
            }
        } catch (Exception e) {
            log.error("[Bailian-OmniV3] 推送文本朗读失败, text={}==>>{}", text, e.getMessage());
        }
    }

    /** 注入系统指令驱动模型生成一轮播报 */
    @Override
    public void speakInstruction(String instruction) {
        if (closed || Fc.isBlank(instruction)) {
            return;
        }
        try {
            boolean deferred = sendTextAndRespond(instruction);
            if (deferred) {
                log.info("[Bailian-OmniV3] 服务端响应在途, 系统指令已暂缓注入待空闲后冲刷, instruction={}", instruction);
            } else {
                log.info("[Bailian-OmniV3] 已注入系统指令驱动播报, instruction={}", instruction);
            }
        } catch (Exception e) {
            log.error("[Bailian-OmniV3] 注入系统指令失败, instruction={}==>>{}", instruction, e.getMessage());
        }
    }

    /** 由模型主动发起第一轮对话 */
    @Override
    public void startConversation() {
        if (closed) {
            return;
        }
        try {
            sendTextAndRespond("系统提示：电话已接通，用户尚未说话。请根据你的角色设定，主动向用户简短问候并引导对话开始，不超过两句话。");
            log.info("[Bailian-OmniV3] 未配置开场语, 已触发模型主动开场, model={}", config.getModel());
        } catch (Exception e) {
            log.error("[Bailian-OmniV3] 触发模型主动开场失败==>>{}", e.getMessage());
        }
    }

    /**
     * 注入文本并触发响应：服务端忙（含本地 create 未获确认）时暂缓，否则立即发送
     *
     * @return true 表示暂缓注入，false 表示已发送
     */
    private boolean sendTextAndRespond(String text) {
        if (responsePending()) {
            pendingInjectText = text;
            log.debug("[Bailian-OmniV3] 服务端响应在途(active={}, autoPending={}, cancelling={}, creating={}), 暂缓注入, text={}",
                    responseActive, autoResponsePending, cancelInFlight, createInFlight, text);
            return true;
        }
        doSendTextAndRespond(text);
        return false;
    }

    /** 下发 response.create（携带 instructions 覆盖本轮系统提示词） */
    private void doSendTextAndRespond(String text) {
        sendResponseCreate(text);
        log.debug("[Bailian-OmniV3] 已发送 response.create(instructions), text={}", text);
    }

    /** 冲刷暂缓的注入：先补发已入会话项的 response.create，再冲刷暂缓文本（运行在 WS 回调线程，异常不得外泄） */
    private void flushPendingInject() {
        // 仍处响应在途态则继续等待
        if (responsePending()) {
            return;
        }
        try {
            if (pendingResponseCreate) {
                pendingResponseCreate = false;
                log.info("[Bailian-OmniV3] 服务端响应已归位, 补发 response.create 触发模型应答, model={}", config.getModel());
                sendResponseCreate(null);
                return;
            }
            String pending = pendingInjectText;
            if (Fc.isBlank(pending)) {
                return;
            }
            pendingInjectText = null;
            log.info("[Bailian-OmniV3] 服务端响应已归位, 冲刷暂缓注入文本, text={}", pending);
            doSendTextAndRespond(pending);
        } catch (Exception e) {
            log.error("[Bailian-OmniV3] 冲刷暂缓注入失败==>>{}", e.getMessage());
        }
    }

    @Override
    public boolean isClosed() {
        return closed;
    }

    /** 关闭会话与连接（幂等） */
    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        try {
            conversation.close();
        } catch (Exception e) {
            log.warn("[Bailian-OmniV3] 关闭连接异常: {}", e.getMessage());
        }
    }

    // ─────────────────────────── 协议事件分发 ───────────────────────────

    /** 把协议事件翻译为统一回调 */
    private void dispatch(JsonObject message) {
        String type = getString(message, "type");
        if (Fc.isBlank(type)) {
            return;
        }
        switch (type) {
            case "input_audio_buffer.speech_started":
                log.debug("[Bailian-OmniV3] 检测到用户开始说话");
                listener.onUserSpeechStarted();
                break;
            case "input_audio_buffer.speech_stopped":
                autoResponsePending = true;
                listener.onUserSpeechStopped();
                break;
            case "conversation.item.input_audio_transcription.completed":
                String userText = getString(message, "transcript");
                if (Fc.isNotBlank(userText)) {
                    log.info("[Bailian-OmniV3] 用户说: {}", userText);
                    listener.onUserTranscript(userText);
                }
                break;
            case "response.created":
                responseActive = true;
                autoResponsePending = false;
                createInFlight = false;
                listener.onResponseCreated();
                break;
            case "session.updated":
                // 固定 24kHz 输出
                listener.onSessionConfigured(BailianRealtimeOmniV3Adapter.OUTPUT_RATE);
                break;
            case "response.audio.delta":
                String delta = getString(message, "delta");
                if (Fc.isNotBlank(delta)) {
                    listener.onBotAudio(Base64.getDecoder().decode(delta));
                }
                break;
            case "response.audio.done":
                listener.onBotAudioDone();
                break;
            case "response.audio_transcript.done":
                String botText = getString(message, "transcript");
                if (Fc.isNotBlank(botText)) {
                    log.info("[Bailian-OmniV3] 模型说: {}", botText);
                    listener.onBotTranscript(botText);
                }
                break;
            case "response.function_call_arguments.done":
                FunctionCallRequest request = new FunctionCallRequest()
                        .setCallId(getString(message, "call_id"))
                        .setName(getString(message, "name"))
                        .setArguments(getString(message, "arguments"));
                log.info("[Bailian-OmniV3] 模型请求调用工具: name={}, callId={}", request.getName(), request.getCallId());
                listener.onFunctionCall(request);
                break;
            case "response.done":
                responseActive = false;
                autoResponsePending = false;
                cancelInFlight = false;
                // 兜底归位：极端时序下 response.created 可能缺失，避免在途标志滞留把后续注入永久卡死
                createInFlight = false;
                listener.onResponseDone(isResponseTruncated(message));
                flushPendingInject();
                break;
            case "error":
                if (isBenignCancelError(message)) {
                    log.warn("[Bailian-OmniV3] 服务端拒绝 response.cancel(无活跃响应), 已忽略, model={}", config.getModel());
                    cancelInFlight = false;
                    flushPendingInject();
                    break;
                }
                // response.create 撞上服务端在途响应同属良性竞态：登记待空闲补发，
                // 绝不上抛——一次协议时序竞态不足以终止整通电话
                if (isBenignCreateBusyError(message)) {
                    log.warn("[Bailian-OmniV3] 服务端拒绝 response.create(另一轮响应在途), 已转为空闲后补发, model={}",
                            config.getModel());
                    createInFlight = false;
                    pendingResponseCreate = true;
                    break;
                }
                log.error("[Bailian-OmniV3] 服务端错误: {}", message);
                listener.onError(message.toString());
                break;
            default:
                break;
        }
    }

    // ─────────────────────────── 内部工具 ───────────────────────────

    /**
     * 服务端是否处于“不可再发起新响应”状态。
     * 除服务端已确认的活跃响应外，还包含两类本地已知的在途窗口：
     * VAD 自动应答（speech_stopped → response.created）与本地 create 未获确认（response.create → response.created）。
     */
    private boolean responsePending() {
        return responseActive || autoResponsePending || cancelInFlight || createInFlight;
    }

    /**
     * 下发 response.create：先置在途标志再发送，response.created 抵达后归位（发送失败则回退标志）
     *
     * @param instructions 本轮系统提示词覆写，为空时不携带（如工具结果触发的续答）
     */
    private void sendResponseCreate(String instructions) {
        JSONObject response = new JSONObject()
                .set("modalities", new JSONArray().set("audio").set("text"));
        if (Fc.isNotBlank(instructions)) {
            response.set("instructions", instructions);
        }
        JSONObject event = new JSONObject()
                .set("type", "response.create")
                .set("response", response);
        createInFlight = true;
        try {
            conversation.sendRaw(event.toString());
        } catch (RuntimeException e) {
            createInFlight = false;
            throw e;
        }
    }

    /** 构建 session.update 事件报文 */
    private JSONObject sessionUpdateJson() {
        JSONObject session = new JSONObject();
        session.set("modalities", new JSONArray().set("text").set("audio"));
        if (Fc.isNotBlank(config.getVoice())) {
            session.set("voice", config.getVoice());
        }
        if (Fc.isNotBlank(config.getInstructions())) {
            session.set("instructions", config.getInstructions());
        }

        // 音频格式：扁平字段
        session.set("input_audio_format", "pcm");
        session.set("output_audio_format", "pcm");

        // 服务端 VAD
        JSONObject turnDetection = new JSONObject()
                .set("type", TURN_SERVER_VAD)
                .set("threshold", config.getTurnDetectionThreshold())
                .set("silence_duration_ms", config.getSilenceDurationMs())
                .set("interrupt_response", true);
        session.set("turn_detection", turnDetection);

        // 用户语音转录
        session.set("input_audio_transcription", new JSONObject().set("model", "qwen3-asr-flash-realtime"));

        // 工具定义
        if (config.hasTools()) {
            session.set("tools", new JSONArray(config.getTools()));
        }

        return new JSONObject()
                .set("type", "session.update")
                .set("session", session);
    }

    /** 16bit 单声道 PCM 2 倍线性插值升采样（8kHz→16kHz） */
    private static byte[] upsample2x(byte[] pcm) {
        int sampleCount = pcm.length / 2;
        if (sampleCount == 0) {
            return pcm;
        }
        byte[] out = new byte[sampleCount * 4];
        for (int i = 0; i < sampleCount; i++) {
            short cur = readSample(pcm, i);
            writeSample(out, i * 2, cur);
            short next = i + 1 < sampleCount ? readSample(pcm, i + 1) : cur;
            writeSample(out, i * 2 + 1, (short) ((cur + next) / 2));
        }
        return out;
    }

    private static short readSample(byte[] pcm, int index) {
        int off = index * 2;
        return (short) ((pcm[off] & 0xFF) | (pcm[off + 1] << 8));
    }

    private static void writeSample(byte[] out, int index, short value) {
        int off = index * 2;
        out[off] = (byte) (value & 0xFF);
        out[off + 1] = (byte) ((value >> 8) & 0xFF);
    }

    /** 判断是否为良性的 response.cancel 拒绝错误 */
    private static boolean isBenignCancelError(JsonObject message) {
        JsonObject error = errorOf(message);
        return Fc.notNull(error)
                && "response.cancel".equals(getString(error, "param"))
                && "invalid_value".equals(getString(error, "code"));
    }

    /**
     * 判断是否为良性 response.create 拒绝错误（另一轮响应在途，属客户端与服务端的时序竞态）。
     * 额外校验报文描述，避免误吞同一 param 下的真实配置错误（如“会话无用户消息”）。
     */
    private static boolean isBenignCreateBusyError(JsonObject message) {
        JsonObject error = errorOf(message);
        if (Fc.isNull(error) || !"response.create".equals(getString(error, "param"))) {
            return false;
        }
        String detail = getString(error, "message");
        return Fc.isNotBlank(detail) && detail.contains("in progress");
    }

    /** 安全取出 error 子对象，缺失或类型不符时返回 null */
    private static JsonObject errorOf(JsonObject message) {
        if (message == null || !message.has("error") || !message.get("error").isJsonObject()) {
            return null;
        }
        return message.getAsJsonObject("error");
    }

    /** response.status 非 completed 即视为截断 */
    private static boolean isResponseTruncated(JsonObject message) {
        if (message == null || !message.has("response") || !message.get("response").isJsonObject()) {
            return false;
        }
        String status = getString(message.getAsJsonObject("response"), "status");
        return Fc.isNotBlank(status) && !"completed".equals(status);
    }

    /** 安全获取 JsonObject 字符串字段（非原始类型视为缺失，不抛异常） */
    private static String getString(JsonObject obj, String key) {
        if (obj == null || !obj.has(key)) {
            return null;
        }
        JsonElement element = obj.get(key);
        if (element == null || !element.isJsonPrimitive()) {
            return null;
        }
        return element.getAsString();
    }
}
