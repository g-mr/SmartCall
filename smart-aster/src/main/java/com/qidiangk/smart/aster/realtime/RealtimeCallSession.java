package com.qidiangk.smart.aster.realtime;

import cn.hutool.core.thread.ThreadUtil;
import com.qidiangk.smart.aster.realtime.function.FunctionCallHandler;
import com.qidiangk.smart.aster.realtime.function.FunctionCallRequest;
import com.qidiangk.smart.aster.realtime.intercept.RealtimeTurnInterceptor;
import com.qidiangk.smart.aster.realtime.intercept.TurnContext;
import com.qidiangk.smart.aster.realtime.media.RealtimeMediaPipeline;
import jodd.util.StringPool;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.asteriskjava.manager.ManagerConnection;
import org.asteriskjava.manager.action.HangupAction;
import org.asteriskjava.manager.response.ManagerResponse;
import top.jpower.core.asterisk.agi.fastagi.support.AgiSupport;
import top.jpower.core.util.utils.Fc;
import top.jpower.core.util.utils.SpringUtil;
import top.jpower.core.util.utils.WavUtil;

import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 端对端实时对话通话会话（单次通话的运行时状态 + 统一事件编排）
 * <br/>
 * 实现厂商中立的 {@link RealtimeSessionListener}，把模型事件翻译为电话侧动作，
 * 是“模型通信”与“媒体流处理”之间的桥接层：
 * <ul>
 *   <li>模型音频 → {@link RealtimeMediaPipeline} 匀速播放 + 留档</li>
 *   <li>VAD 事件 → 打断（Barge-in）编排</li>
 *   <li>静默事件 → {@link RealtimeIdleMonitor} 引导播报与静默挂机</li>
 *   <li>轮次事件 → 业务拦截器链（beforeTurn/afterTurn）</li>
 *   <li>工具调用事件 → 业务侧 {@link FunctionCallHandler}，结果回传模型</li>
 * </ul>
 * 生命周期与单通电话绑定，由 {@code RealtimeGranter} 创建与销毁，不可复用。
 *
 * @author mr.g
 */
@Slf4j
public class RealtimeCallSession implements RealtimeSessionListener {

    /** 开场仲裁等待窗口（ms）：接通后先听一拍，窗口内用户已开口则不强行播报开场语 */
    private static final long GREETING_ARBITRATION_MS = 500L;

    private final RealtimeModelAdapter adapter;
    private final RealtimeSessionConfig config;
    private final AgiSupport support;
    private final RealtimeMediaPipeline pipeline;
    private final List<RealtimeTurnInterceptor> interceptors;
    private final List<FunctionCallHandler> functionHandlers;
    private final TurnContext turnContext;
    /** 静默监控（引导超时 + 静默挂机，厂商中立） */
    private final RealtimeIdleMonitor idleMonitor;
    /** AMI 连接（带外挂机用，可为 null，缺失时退化为 AGI 挂机） */
    private final ManagerConnection managerConnection;
    @Getter
    private final String channelName;

    /** 模型会话（厂商中立接口，bindModelSession 后可用） */
    private volatile RealtimeModelSession modelSession;

    /** 用户最后一句话 */
    private final AtomicReference<String> lastUserText = new AtomicReference<>(StringPool.EMPTY);
    /** 当前这轮模型应答文本 */
    private final AtomicReference<String> botText = new AtomicReference<>(StringPool.EMPTY);
    /** 当前这轮模型音频留档数据（按模型输出采样率封装的 WAV，与 botText 对应） */
    private final AtomicReference<byte[]> botAudio = new AtomicReference<>();

    /** 响应序号（response.created 递增） */
    private final AtomicLong responseSeq = new AtomicLong();
    /** 本轮已接收的模型音频字节数（对账用） */
    private final AtomicLong receivedBytes = new AtomicLong();
    /** 本轮开始时的已投喂字节快照（对账：差值即本轮播放量） */
    private final AtomicLong playedSnapshot = new AtomicLong();

    /** 接通后用户是否已先开口（开场仲裁：先说则不强行播报开场语） */
    private final AtomicBoolean userSpokeFirst = new AtomicBoolean(false);

    /** 是否处于打断状态（打断后丢弃未播放音频） */
    private volatile boolean interrupted = false;
    /** 模型是否正在生成响应（response.created → response.done 区间，静默判定用） */
    private volatile boolean responseGenerating = false;
    /** 用户是否正在说话（speech_started → speech_stopped 区间，静默判定用） */
    private volatile boolean userSpeaking = false;
    /** 节点主动停止 */
    private volatile boolean stopped = false;
    /** 模型连接是否已关闭 */
    private volatile boolean closed = false;
    /** 错误信息 */
    private volatile String error;
    /** 会话终止信号：模型连接关闭/出错时 countDown，供主循环事件驱动等待 */
    private final CountDownLatch overLatch = new CountDownLatch(1);

    public RealtimeCallSession(RealtimeModelAdapter adapter, RealtimeSessionConfig config, AgiSupport support,
                               RealtimeMediaPipeline pipeline,
                               List<RealtimeTurnInterceptor> interceptors,
                               List<FunctionCallHandler> functionHandlers) {
        this.adapter = adapter;
        this.config = config;
        this.support = support;
        this.pipeline = pipeline;
        this.managerConnection = SpringUtil.getBean(ManagerConnection.class);
        this.channelName = support.channel().getName();
        this.interceptors = interceptors.stream()
                .sorted(Comparator.comparingInt(RealtimeTurnInterceptor::order)).toList();
        this.functionHandlers = functionHandlers;
        this.turnContext = new TurnContext(config, channelName);
        this.idleMonitor = new RealtimeIdleMonitor(config, channelName, new IdleCallback());
    }

    /** 绑定模型会话（连接建立后调用） */
    public void bindModelSession(RealtimeModelSession modelSession) {
        this.modelSession = modelSession;
    }

    /**
     * 推送文本给模型，由其作为一轮响应自然朗读出来：
     * 音频经正常响应链路匀速播放，用户可随时说话打断（Barge-in），
     * 用户音频上送与转写不受影响，亦不与后续模型音频抢占通道
     */
    private void speakText(String text) {
        RealtimeModelSession session = modelSession;
        if (Fc.isNull(session) || session.isClosed()) {
            log.warn("[Realtime] 模型会话不可用, 跳过文本朗读, channel={}", channelName);
            return;
        }
        session.speakText(text);
    }

    /** 会话是否应结束（连接关闭 / 媒体流关闭 / 出错） */
    public boolean isOver() {
        return closed || pipeline.isSessionClosed() || Fc.isNotBlank(error);
    }

    /**
     * 阻塞等待会话终止（模型连接关闭/出错），事件驱动唤醒，无需外部轮询
     *
     * @param timeout 超时时长（仅作信号丢失兜底，正常场景由事件立即唤醒）
     * @param unit    时间单位
     * @return true=会话已终止 false=超时后会话仍在进行
     * @throws InterruptedException 当前线程被中断（如电话挂断时框架中断 AGI 线程）
     */
    public boolean awaitOver(long timeout, TimeUnit unit) throws InterruptedException {
        return overLatch.await(timeout, unit);
    }

    /** 用户最后一句话（节点结果） */
    public String getLastUserText() {
        return lastUserText.get();
    }

    /**
     * 会话建立完成：触发拦截器 onSessionStart，延迟一拍仲裁后发起开场：
     * 配置了开场语则注入对话流播报，否则由模型基于提示词主动开场。
     * <br/>
     * 开场与普通模型响应同链路，由会话内部驱动播报，外部调用方无需显式调用朗读接口
     */
    public void fireSessionStart() {
        forEachInterceptor(i -> i.onSessionStart(turnContext));
        // 静默监控随会话启动（未启用时内部直接跳过）
        idleMonitor.start();
        // 接通瞬间用户可能正在说“喂？”，延迟一拍再触发，避免开场与用户抢话
        ThreadUtil.execute(() -> {
            ThreadUtil.sleep(GREETING_ARBITRATION_MS);
            if (isOver()) {
                return;
            }
            if (userSpokeFirst.get()) {
                log.info("[Realtime] 用户已先开口, 跳过开场播报, channel={}", channelName);
                return;
            }
            if (config.hasGreeting()) {
                speakText(config.getGreeting());
                return;
            }
            // 未配置开场语：触发模型基于提示词主动发起第一轮对话
            RealtimeModelSession session = modelSession;
            if (Fc.isNull(session) || session.isClosed()) {
                log.warn("[Realtime] 模型会话不可用, 跳过模型主动开场, channel={}", channelName);
                return;
            }
            session.startConversation();
        });
    }

    /**
     * 通道用户音频回调（8kHz 16位单声道 PCM，无 WAV 头）：
     * 直接上送模型（编码由模型会话内部处理），同时内存留档（待转写结果到达时取出上送）。
     * <br/>
     * 运行在媒体流连接读取线程，回调内不得阻塞。
     */
    public void onUserAudio(byte[] pcm) {
        if (stopped) {
            return;
        }
        if (Fc.notNull(modelSession) && !modelSession.isClosed()) {
            modelSession.appendAudio(pcm);
        }
        pipeline.archiveUserAudio(pcm);
    }

    /**
     * 会话结束清理：停止播放 -> 关闭模型连接 -> 触发拦截器 onSessionEnd
     * <br/>
     * 媒体流会话由框架随通话统一关闭，此处不主动 close
     */
    public void shutdown() {
        stopped = true;
        idleMonitor.stop();
        pipeline.stopPlayback();
        if (Fc.notNull(modelSession)) {
            modelSession.close();
        }
        forEachInterceptor(i -> i.onSessionEnd(turnContext));
    }

    /** 诊断统计：写入失败丢弃块数 */
    public long getDroppedFrames() {
        return pipeline.getDroppedFrames();
    }

    /** 诊断统计：写入失败丢弃字节数 */
    public long getDroppedBytes() {
        return pipeline.getDroppedBytes();
    }

    // ─────────────────────────── 统一事件回调实现 ───────────────────────────

    @Override
    public void onUserSpeechStarted() {
        // 开场仲裁：记录用户已先开口，开场播报窗口内据此放弃强行播报
        userSpokeFirst.set(true);
        userSpeaking = true;
        idleMonitor.touch();
        // ── 实时打断（Barge-in）：用户在模型播放中说话 ──
        boolean playing = pipeline.isPlaying();
        log.debug("[Realtime] 服务端 VAD 检测到用户开始说话, 播放中={}, channel={}", playing, channelName);
        if (playing) {
            log.info("[Realtime] 检测到用户打断, 停止模型播放, channel={}", channelName);
            interrupted = true;
            turnContext.setInterrupted(true);
            // 清空待投喂缓冲与播放器未播队列，停止 TTS 播放
            pipeline.interrupt();
            RealtimeModelSession session = modelSession;
            if (Fc.notNull(session)) {
                session.cancelResponse();
            }
        }
    }

    @Override
    public void onUserSpeechStopped() {
        userSpeaking = false;
        idleMonitor.touch();
    }

    @Override
    public void onUserTranscript(String transcript) {
        lastUserText.set(transcript);
        turnContext.setUserText(transcript);
        // 用户开口应答，连续静默计数清零
        idleMonitor.onUserReply();
        // 取出与本句转写对应的用户音频留档（内存 PCM），无语音时传 null
        byte[] userPcm = pipeline.drainUserAudio();
        support.realtimeData(false, userPcm.length == 0 ? null : userPcm, transcript);
    }

    @Override
    public void onSessionConfigured(Integer serverOutputSampleRate) {
        log.debug("[Realtime] 会话配置已生效, 服务端输出采样率={}", serverOutputSampleRate);
    }

    @Override
    public void onResponseCreated() {
        // 新一轮响应开始，复位打断状态与对账计数
        interrupted = false;
        responseGenerating = true;
        idleMonitor.touch();
        responseSeq.incrementAndGet();
        receivedBytes.set(0);
        playedSnapshot.set(pipeline.getPlayedBytes());
        turnContext.beginTurn();
        forEachInterceptor(i -> i.beforeTurn(turnContext));
        log.debug("[Realtime] 模型新一轮响应开始, 打断状态已复位");
    }

    @Override
    public void onBotAudio(byte[] pcm) {
        // 竞态兜底：response.created 晚于首批音频到达（事件乱序）且本轮尚无数据时复位打断标志，避免首批音频被误丢
        if (interrupted && receivedBytes.get() == 0) {
            log.debug("[Realtime] 新响应首批音频早于 response.created 到达, 复位打断标志, seq={}", responseSeq.get());
            interrupted = false;
        }
        // 留档始终累积（含被打断前已生成的部分）
        pipeline.archiveBotAudio(pcm);
        receivedBytes.addAndGet(pcm.length);
        if (interrupted) {
            log.debug("[Realtime] 打断期间丢弃模型音频 {} 字节", pcm.length);
            return;
        }
        // 入匀速投喂队列，按 20ms 节拍写入播放器（消除 delta 突发到达造成的突发快放）
        pipeline.feedBotAudio(pcm);
    }

    @Override
    public void onBotAudioDone() {
        byte[] data = pipeline.drainBotAudio();
        if (data.length == 0) {
            return;
        }
        // 模型本轮音频内存留档（含被打断前已生成的部分），拦截器持有原始 PCM
        turnContext.setBotAudio(data);
        botAudio.set(WavUtil.wrapPcm(data, adapter.getOutputSampleRate(config)));
    }

    @Override
    public void onBotTranscript(String transcript) {
        botText.set(transcript);
        turnContext.setBotText(transcript);
    }

    @Override
    public void onResponseDone() {
        responseGenerating = false;
        idleMonitor.touch();
        // 一轮响应结束，推送机器人话语到实时会话（音频与文本严格对应）
        support.realtimeData(true, botAudio.get(), botText.get());
        forEachInterceptor(i -> i.afterTurn(turnContext));
        // 字节对账：接收量与播放量差异可定位丢字发生在传输侧还是播放侧
        long played = pipeline.getPlayedBytes() - playedSnapshot.get();
        int bytesPerMs = adapter.getOutputSampleRate(config) * 2 / 1000;
        log.debug("[Realtime] 本轮音频对账, 接收={}字节(≈{}ms), 已播放={}字节(≈{}ms), seq={}",
                receivedBytes.get(), receivedBytes.get() / bytesPerMs, played, played / bytesPerMs, responseSeq.get());
        botAudio.set(null);
        botText.set(StringPool.EMPTY);
    }

    @Override
    public void onFunctionCall(FunctionCallRequest request) {
        RealtimeModelSession session = modelSession;
        if (Fc.isNull(session)) {
            return;
        }
        FunctionCallHandler handler = Fc.isEmpty(functionHandlers) ? null
                : functionHandlers.stream().filter(h -> h.supports(request)).findFirst().orElse(null);
        if (Fc.isNull(handler)) {
            log.warn("[Realtime] 模型请求调用工具[{}]但无可用 FunctionCallHandler, 回传失败结果, callId={}",
                    request.getName(), request.getCallId());
            session.submitFunctionResult(request.getCallId(), "{\"error\":\"no handler for tool: " + request.getName() + "\"}");
            return;
        }
        log.info("[Realtime] 模型请求调用工具[{}], callId={}, arguments={}", request.getName(), request.getCallId(), request.getArguments());
        // 业务侧异步执行工具，结果回传模型驱动后续应答
        handler.handle(request, result -> {
            if (Fc.isNull(result)) {
                return;
            }
            if (!session.isClosed()) {
                session.submitFunctionResult(result.getCallId(), result.getOutput());
            }
        });
    }

    @Override
    public void onError(String message) {
        error = message;
        overLatch.countDown();
    }

    @Override
    public void onClosed(int code, String reason) {
        closed = true;
        overLatch.countDown();
    }

    // ─────────────────────────── 静默监控回调 ───────────────────────────

    /**
     * 把静默事件翻译为模型播报与挂机动作（运行在监控器巡检线程，均为非阻塞操作）
     */
    private class IdleCallback implements RealtimeIdleMonitor.Callback {

        @Override
        public boolean isBusy() {
            return userSpeaking || responseGenerating || pipeline.isBotAudioPlaying();
        }

        @Override
        public String busyDetail() {
            return "用户说话中=" + userSpeaking + ", 响应生成中=" + responseGenerating
                    + ", 模型音频播放中=" + pipeline.isBotAudioPlaying();
        }

        @Override
        public void onIdlePrompt(int idleCount) {
            speakInstruction("系统提示：用户长时间未说话。请结合当前对话上下文，简短地主动引导用户继续对话，不超过一句话。",
                    "请问您还在吗？");
        }

        @Override
        public void onIdleClosing() {
            if (config.hasIdleHangupText()) {
                speakText(config.getIdleHangupText());
                return;
            }
            speakInstruction("系统提示：用户多次长时间未回应，本通电话即将结束。请礼貌告知用户并简短道别，不超过一句话。",
                    "长时间未收到您的回应，本次通话即将结束，再见。");
        }

        @Override
        public void onIdleHangup() {
            log.info("[Realtime] 静默挂机结束语播报完毕, 挂断通话, channel={}", channelName);
            // 先关模型会话（非阻塞）：停止模型流量并唤醒主循环收尾
            if (Fc.notNull(modelSession)) {
                modelSession.close();
            }
            // 带外挂机：AGI 命令通道正被 EXEC AudioSocket 占用，同步/异步 AGI HANGUP 在此期间均无法被 Asterisk 处理，
            // 必须走 AMI；异步回调模式不阻塞监控巡检线程，响应异常时再退化
            if (Fc.notNull(managerConnection)) {
                try {
                    managerConnection.sendAction(new HangupAction(channelName), RealtimeCallSession.this::onAmiHangupResponse);
                    return;
                } catch (Exception e) {
                    log.warn("[Realtime] AMI 挂机下发失败, 退化为断流+AGI挂机, channel={}==>>{}", channelName, e.getMessage());
                }
            }
            hangupFallback();
        }
    }

    /**
     * AMI 挂机响应判定：响应失败时退化为断流+AGI挂机（通道已不存在视为挂机已生效）
     */
    private void onAmiHangupResponse(ManagerResponse response) {
        if (Fc.isNull(response)) {
            log.warn("[Realtime] AMI 挂机响应为空, 退化为断流+AGI挂机, channel={}", channelName);
            hangupFallback();
            return;
        }
        String responseTag = response.getResponse();
        if (Fc.isBlank(responseTag) || "Success".equalsIgnoreCase(responseTag)) {
            return;
        }
        String message = response.getMessage();
        // 通道已不存在：说明已被挂断（如用户先挂机），无需退化
        if (Fc.notNull(message) && message.toLowerCase().contains("does not exist")) {
            return;
        }
        log.warn("[Realtime] AMI 挂机响应异常, 退化为断流+AGI挂机, channel={}==>>{}:{}", channelName, responseTag, message);
        hangupFallback();
    }

    /**
     * 挂机退化路径：主动断开 AudioSocket 媒体流，使 Asterisk 退出 EXEC AudioSocket 应用，
     * 释放被其占用的 AGI 命令通道，随后 AGI HANGUP 才能真正被处理（异步执行，阻塞不拖累监控）
     */
    private void hangupFallback() {
        try {
            pipeline.closeStreamSession();
        } catch (Exception e) {
            log.warn("[Realtime] 关闭媒体流会话异常, channel={}==>>{}", channelName, e.getMessage());
        }
        ThreadUtil.execute(() -> {
            try {
                support.hangup();
            } catch (Exception e) {
                log.warn("[Realtime] 退化 AGI 挂机执行异常, channel={}==>>{}", channelName, e.getMessage());
            }
        });
    }

    /**
     * 注入系统指令驱动模型生成一轮播报，不支持指令的模型退化为原文朗读预设文案
     */
    private void speakInstruction(String instruction, String fallbackText) {
        RealtimeModelSession session = modelSession;
        if (Fc.isNull(session) || session.isClosed()) {
            log.warn("[Realtime] 模型会话不可用, 跳过指令播报, channel={}", channelName);
            return;
        }
        try {
            session.speakInstruction(instruction);
        } catch (UnsupportedOperationException e) {
            session.speakText(fallbackText);
        }
    }

    // ─────────────────────────── 内部工具 ───────────────────────────

    /** 顺序执行拦截器链，单个拦截器异常不影响通话 */
    private void forEachInterceptor(java.util.function.Consumer<RealtimeTurnInterceptor> action) {
        for (RealtimeTurnInterceptor interceptor : interceptors) {
            try {
                action.accept(interceptor);
            } catch (Exception e) {
                log.warn("[Realtime] 轮次拦截器[{}]执行异常==>>{}", interceptor.getClass().getSimpleName(), e.getMessage());
            }
        }
    }
}
