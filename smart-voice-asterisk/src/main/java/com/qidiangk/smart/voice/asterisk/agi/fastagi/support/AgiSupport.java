package com.qidiangk.smart.voice.asterisk.agi.fastagi.support;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.exceptions.ExceptionUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.io.IoUtil;
import cn.hutool.core.thread.ThreadUtil;
import cn.hutool.core.util.CharUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.extra.spring.SpringUtil;
import lombok.Getter;
import lombok.SneakyThrows;
import lombok.experimental.Accessors;
import lombok.extern.slf4j.Slf4j;
import org.asteriskjava.fastagi.AgiChannel;
import org.asteriskjava.fastagi.AgiRequest;
import com.qidiangk.smart.voice.asterisk.audio.*;
import com.qidiangk.smart.voice.asterisk.dto.AsrIdle;
import com.qidiangk.smart.voice.asterisk.dto.AsrNoInterrupt;
import com.qidiangk.smart.voice.asterisk.media.AudioSocketConnection;
import com.qidiangk.smart.voice.asterisk.media.AudioSocketProtocol;
import com.qidiangk.smart.voice.asterisk.media.AudioSocketSessionManager;
import com.qidiangk.smart.voice.asterisk.media.MediaStreamSession;
import com.qidiangk.smart.voice.asterisk.properties.AsteriskMediaProperties;
import com.qidiangk.smart.voice.asterisk.properties.AsteriskProperties;
import top.jpower.core.util.constants.StringPool;
import top.jpower.core.util.utils.Fc;

import java.io.*;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.CancellationException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * AGI 业务支撑基类
 * <br />
 * 所有音频交互均通过 AudioSocket 实时媒体流完成，全双工传输：
 * <ul>
 *   <li>播放：{@link #playback} 由 TTS 实时合成 PCM 推送到 Asterisk</li>
 *   <li>识别：{@link #radio} 将用户语音实时送入 ASR，支持说话打断播报</li>
 *   <li>收号：{@link #received} 通过媒体流中的 DTMF 帧接收用户按键</li>
 *   <li>裸流：{@link #streamSession} 提供原始音频读写，用于自定义录音、转存、对接第三方实时语音模型等</li>
 * </ul>
 * <br />
 * <b>通道命令副作用：</b>{@link #exec} / {@link #setVariable} / {@link #getVariable} / {@link #hangup}
 * 均需独占 AGI 命令通道，执行前会先行关闭实时媒体流会话（向 Asterisk 发送终止帧使 AudioSocket 应用退出）；
 * 之后如需继续使用媒体流，调用 {@link #streamSession()} 会按新 UUID 自动重建
 *
 * @author mr.g
 */
@Slf4j
@Accessors(fluent = true)
public abstract class AgiSupport {

    @Getter
    private final AgiChannel channel;
    @Getter
    private final AgiRequest request;
    @Getter
    private final Thread thread;
    private AsrClient asrClient;
    private TtsClient ttsClient;
    private boolean asrInitialized;
    private boolean ttsInitialized;
    private final Object clientLock = new Object();
    private final Object streamLock = new Object();
    private final AtomicBoolean cleared = new AtomicBoolean();

    /**
     * 是否机器人主动挂断
     * 没有挂断值是null
     */
    @Getter
    private Boolean isBotHuang;

    private final AgiHangupEventManager agiHangupEventManager = SpringUtil.getBean(AgiHangupEventManager.class);
    private final AsteriskMediaProperties mediaProperties = SpringUtil.getBean(AsteriskMediaProperties.class);
    private final AsteriskProperties asteriskProperties = SpringUtil.getBean(AsteriskProperties.class);
    private final AudioSocketSessionManager streamSessionManager = SpringUtil.getBean(AudioSocketSessionManager.class);

    /**
     * 实时媒体流会话（懒初始化，同一通话内复用）
     */
    private volatile MediaStreamSession streamSession;
    private volatile CompletableFuture<Void> streamExecution = CompletableFuture.completedFuture(null);

    /**
     * 当前 ASR 识别的音频写入端（向 ASR 管道发送 EOF 即结束投喂）
     */
    private volatile WavStreamWriter asrSink;

    /**
     * 当前 ASR 识别的通道音频投喂监听器
     */
    private volatile Consumer<byte[]> asrFeedListener;

    /**
     * MixMonitor 录音ID通道变量名前缀：i() 回填 Asterisk 分配的录音ID，供 stopMixMonitor 精确停止本次录音
     */
    private static final String MONITOR_ID_VAR_PREFIX = "monitorId";

    public AgiSupport(AgiChannel channel, AgiRequest request, Thread thread) {
        this.channel = channel;
        this.request = request;
        this.thread = thread;

        // 添加监听
        agiHangupEventManager.addAgi(channel.getUniqueId());
    }

    /**
     * 实时数据
     *
     * @param isBot   是否是机器人话语
     * @param pcm     说话内容语音（8kHz 16位线性 PCM），机器人话语为 TTS 合成音频，用户话语为通道采集音频，无语音场景为 null
     * @param content 说话内容
     */
    public abstract void realtimeData(Boolean isBot, byte[] pcm, String content);

    /**
     * 初始化asr
     *
     * @return asrClient
     */
    protected abstract AsrClient initAsr();

    /**
     * 初始化tts
     *
     * @return ttsClient
     */
    protected abstract TtsClient initTts();

    /** 按需获取 ASR，空结果也只初始化一次。 */
    public AsrClient asrClient() {
        synchronized (clientLock) {
            checkNotCleared();
            if (!asrInitialized) {
                AsrClient created = initAsr();
                if (cleared.get()) {
                    closeResource(created);
                    checkNotCleared();
                }
                asrClient = created;
                asrInitialized = true;
            }
            return asrClient;
        }
    }

    /** 按需获取 TTS，不连带创建 ASR 或媒体流。 */
    public TtsClient ttsClient() {
        synchronized (clientLock) {
            checkNotCleared();
            if (!ttsInitialized) {
                TtsClient created = initTts();
                if (cleared.get()) {
                    closeResource(created);
                    checkNotCleared();
                }
                ttsClient = created;
                ttsInitialized = true;
            }
            return ttsClient;
        }
    }

    private void checkNotCleared() {
        if (cleared.get()) {
            throw new IllegalStateException("通话资源已释放");
        }
    }

    /**
     * 1=呼入 2=呼出
     */
    public String getCallType() {
        return request.getParameter("type");
    }

    public String getPhone() {
        return Fc.toStr(request.getDnid(), request.getCallerIdNumber());
    }

    public String getUniqueId() {
        return channel.getUniqueId();
    }

    public String getName() {
        return channel.getName();
    }

    /**
     * 开始双向录音
     *
     * @param url  上传成功后回调的 URL
     * @return 录音ID
     */
    public String mixMonitor(String url) {
        // 录音ID由 Java 侧生成并作为字面值注入上传命令，不依赖 MixMonitor i() 变量在命令执行时的替换：
        // 通道异常拆除（如 AGI 非零退出）时 ${i变量} 会被解析为空，导致回传 recordId 缺失、上传接口校验失败
        String recordId = IdUtil.objectId();
        String file = StrUtil.appendIfMissing(File.separator + "data", File.separator) + "file" + File.separator + recordId + ".wav";

        String dir = FileUtil.getParent(file, 1);
        if (StrUtil.isNotBlank(dir)) {
            exec("System", StrUtil.format("mkdir -p '{}'", dir));
        }

        // i() 仅用于回填 Asterisk 分配的录音ID，供 stopMixMonitor 精确停止本次录音（避免误停同通道的其他录音）
        String command = StrUtil.format("curl -sf -m 120 -F recordId={} -F file=@{} {} && rm -f {}",
                recordId, file, url, file);
        String options = "i(" + MONITOR_ID_VAR_PREFIX + recordId + ")";
        exec("MixMonitor", file, options, command);

        return recordId;
    }

    /**
     * 停止录音
     *
     * @param recordId {@link #mixMonitor} 返回的录音ID
     */
    public void stopMixMonitor(String recordId) {
        // 由 recordId 还原 i() 变量名，取回 Asterisk 分配的录音ID后再精确停止对应录音
        String monitorId = getVariable(MONITOR_ID_VAR_PREFIX + recordId);
        if (StrUtil.isBlank(monitorId)) {
            log.warn("停止录音跳过：未取到 Asterisk 录音ID[recordId={}]", recordId);
            return;
        }
        exec("StopMixMonitor", monitorId);
    }

    @SneakyThrows
    public void answer() {
        beforeCommand();
        channel.answer();
    }

    @SneakyThrows
    public void hangup() {
        beforeCommand();
        isBotHuang = Boolean.TRUE;
        channel.hangup();
    }

    public boolean isHangup() {
        return agiHangupEventManager.isAgiHangup(getUniqueId());
    }

    /**
     * 注册挂机回调：AMI 挂机事件到达即异步触发，取代轮询延迟
     * <br />
     * 若注册时通道已挂断（挂机事件先于注册到达），回调会立即补触发一次
     *
     * @param callback 挂机时执行的动作（内部保证至多触发一次）
     */
    public void registerHangupCallback(Runnable callback) {
        agiHangupEventManager.registerHangupCallback(getUniqueId(), callback);
    }

    @SneakyThrows
    public int exec(String application) {
        beforeCommand();
        return channel.exec(application);
    }

    @SneakyThrows
    public int exec(String application, String... options) {
        beforeCommand();

        return channel.exec(application, options);
    }

//    public void playMusicOnHold() throws AgiHangupException {
//        try {
//            if (streamSession != null && !streamSession.isClosed()) {
//                log.info("播放音乐保持，先行释放实时流会话[通道={}]", getUniqueId());
//                streamSession.close();
//            }
//            channel.playMusicOnHold();
//        } catch (AgiHangupException e){
//            throw e;
//        } catch (AgiException e){
//            log.error("播放音乐失败==={}", ExceptionUtil.stacktraceToString(e));
//        }
//    }
//
//    public void playMusicOnHold(String musicOnHoldClass) throws AgiHangupException {
//        try {
//            if (streamSession != null && !streamSession.isClosed()) {
//                log.info("播放音乐保持，先行释放实时流会话[通道={}]", getUniqueId());
//                streamSession.close();
//            }
//            channel.playMusicOnHold(musicOnHoldClass);
//        } catch (AgiHangupException e){
//            throw e;
//        } catch (AgiException e){
//            log.error("播放音乐失败==={}", ExceptionUtil.stacktraceToString(e));
//        }
//    }
//
//    @SneakyThrows
//    public void stopMusicOnHold() {
//        channel.stopMusicOnHold();
//    }

    @SneakyThrows
    public void setVariable(String name, String value) {
        beforeCommand();
        channel.setVariable(name, value);
    }

    @SneakyThrows
    public String getVariable(String name) {
        beforeCommand();
        return channel.getVariable(name);
    }

    /**
     * 播放语音
     * <br />
     * 可以通过 {@link #stopPlay()} 进行停止
     *
     * @param say 播放内容
     */
    public void playback(String say) {
        ttsClient();
        MediaStreamSession session = ensureStreamSession();
        if (session == null) {
            log.error("播放失败，媒体流会话不可用[通道={}]=={}", getUniqueId(), say);
            return;
        }
        log.info("播放内容=={}", say);
        realtimeData(true, playVoice(session, say, true), say);
    }

    /**
     * 停止当前播放
     */
    public void stopPlay() {
        MediaStreamSession session = streamSession;
        if (session != null) {
            session.stopPlay();
        }
    }

    public String received(String say, String end) {
        return received(say, end, -1);
    }

    /**
     * 收号
     * <br />
     * 播放提示音后，通过媒体流中的 DTMF 帧接收用户按键
     *
     * @param say        播放内容
     * @param end        结束字符
     * @param timeout    超时时间
     * @return 收号内容
     */
    public String received(String say, String end, long timeout) {
        ttsClient();
        MediaStreamSession session = ensureStreamSession();
        if (session == null) {
            log.error("收号失败，媒体流会话不可用[通道={}]=={}", getUniqueId(), say);
            return null;
        }
        return streamReceived(session, say, end, timeout);
    }

    /**
     * 录音
     *
     * @return 录音内容
     */
    public String radio() {
        return radio(null, null, null);
    }

    public String radio(String say) {
        return radio(say, null, null);
    }


    public String radio(String say, AsrIdle asrIdle) {
        return radio(say, asrIdle, null);
    }

    public String radio(String say, List<AsrNoInterrupt> asrNoInterrupts) {
        return radio(say, null, asrNoInterrupts);
    }

    /**
     * 边播边录音，一旦有录音立马进行打断
     * <br />
     * 锁机制，一个通话只能同时一条,确保线程安全
     * <br />
     * 用户语音经媒体流实时送入 ASR，说话即打断播报，全程全双工传输
     *
     * @param say             播报内容,为空代表不播放
     * @param asrIdle         长时间无ASR
     * @param asrNoInterrupts 识别不打断的内容
     * @return 录音内容
     */
    public synchronized String radio(String say, AsrIdle asrIdle, List<AsrNoInterrupt> asrNoInterrupts) {
        asrClient();
        if (StrUtil.isNotBlank(say) || (asrIdle != null && StrUtil.isNotBlank(asrIdle.idleSay()))) {
            ttsClient();
        }
        MediaStreamSession session = ensureStreamSession();
        if (session == null) {
            log.error("录音识别失败，媒体流会话不可用[通道={}]", getUniqueId());
            return "";
        }
        return streamRadio(session, say, asrIdle, asrNoInterrupts);
    }

    /**
     * 获取实时媒体流会话（懒建立，同一通话内复用）
     * <br />
     * TTS 播放与 ASR 识别已由本类的 {@link #playback} / {@link #received} / {@link #radio}
     * 统一封装，业务方拿到会话后用于裸音频流操作：
     * <ul>
     *   <li>获取通道音频：{@link MediaStreamSession#addRawAudioListener} / {@link MediaStreamSession#capture}</li>
     *   <li>推送外部音频：{@link MediaStreamSession#createPlayer} / {@link MediaStreamSession#pump}</li>
     * </ul>
     * 典型场景：对接端到端实时语音大模型、自定义录音转存等。
     *
     * @return 会话，建立失败返回 null
     */
    public MediaStreamSession streamSession() {
        return ensureStreamSession();
    }

    private void checkCommandOwner() {
        if (Thread.currentThread() != thread) {
            throw new IllegalStateException("AGI 命令只能由所属通话线程执行");
        }
    }

    private void beforeCommand() {
        checkCommandOwner();
        checkNotCleared();
        synchronized (streamLock) {
            MediaStreamSession session = streamSession;
            if (session != null) {
                session.close();
            }
            awaitStreamExecution();
            checkNotCleared();
        }
    }

    private void awaitStreamExecution() {
        long timeout = mediaProperties.getStream().getCommandReleaseTimeout();
        if (timeout <= 0) {
            throw new IllegalStateException("AGI 命令归还期限必须为正数");
        }
        try {
            streamExecution.get(timeout, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("等待 AGI 命令通道时被中断", e);
        } catch (ExecutionException | TimeoutException e) {
            throw new IllegalStateException("AudioSocket 尚未归还 AGI 命令通道", e);
        }
    }

    /**
     * 懒建立实时媒体流会话（同一通话内复用）
     * <br />
     * 流程：注册 UUID → 异步执行 AudioSocket 应用（占用 AGI 通道直至连接结束）→
     * Asterisk 反向连接本服务 → 按 UUID 精确匹配建立双向音频流。
     * <br />
     * 电话挂断时 Asterisk 会自动关闭 AudioSocket 连接，会话随之失效。
     *
     * @return 会话，建立失败返回 null
     */
    private MediaStreamSession ensureStreamSession() {
        if (cleared.get()) {
            return null;
        }
        MediaStreamSession session = streamSession;
        if (session != null && !session.isClosed()) {
            return session;
        }
        synchronized (streamLock) {
            if (cleared.get()) {
                return null;
            }
            session = streamSession;
            if (session != null && !session.isClosed()) {
                return session;
            }
            checkCommandOwner();
            awaitStreamExecution();
            String uuid = streamSessionManager.register();
            CompletableFuture<Void> execution = new CompletableFuture<>();
            streamExecution = execution;
            try {
                // AudioSocket 应用会阻塞直至连接结束，必须异步执行
                ThreadUtil.execAsync(() -> {
                    try {
                        checkNotCleared();
                        channel.exec("AudioSocket", uuid, mediaProperties.getStreamAddress());
                        streamSessionManager.fail(uuid, new IllegalStateException("AudioSocket 应用已退出"));
                    } catch (Throwable e) {
                        log.warn("执行 AudioSocket 应用失败[通道={}, error={}]", getUniqueId(), e.getClass().getSimpleName());
                        streamSessionManager.fail(uuid, e);
                    } finally {
                        execution.complete(null);
                    }
                });
            } catch (RuntimeException e) {
                execution.complete(null);
                streamSessionManager.unregister(uuid);
                throw e;
            }
            try {
                AudioSocketConnection connection = streamSessionManager.await(uuid, mediaProperties.getStream().getConnectTimeout());
                if (cleared.get()) {
                    closeResource(connection);
                    return null;
                }
                streamSession = new MediaStreamSession(connection, getUniqueId());
                log.info("实时媒体流已建立[通道={}]", getUniqueId());
                return streamSession;
            } catch (Exception e) {
                if (e instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
                streamSessionManager.unregister(uuid);
                log.warn("实时媒体流建立失败[通道={}, error={}]", getUniqueId(), e.getClass().getSimpleName());
                return null;
            }
        }
    }

    /**
     * 通过会话播放 TTS 语音（阻塞方法，直到播放完成或被打断）
     * <br />
     * TTS 在后台线程合成 PCM 写入缓冲，播放线程同步将缓冲推送到通道，
     * 合成完成后即可拿到完整语音数据用于实时反馈。
     *
     * @param session       实时媒体流会话
     * @param say           播放内容
     * @param interruptible 是否允许外部打断
     * @return 合成的语音 PCM（8kHz 16位线性），合成失败返回 null
     */
    private byte[] playVoice(MediaStreamSession session, String say, boolean interruptible) {
        if (session.isClosed()) {
            return null;
        }
        TtsClient ttsClient = ttsClient();
        if (ttsClient == null) {
            log.error("TTS 合成失败，TTS 客户端为空不可用[播放内容={}]，请检查TTS初始化程序", say);
            return null;
        }

        // 缓冲不随流关闭而失效，保证合成结果可完整回传
        ByteArrayOutputStream pcmBuffer = new ByteArrayOutputStream();
        AtomicReference<TtsResult> synthesis = new AtomicReference<>();
        AtomicBoolean inputEof = new AtomicBoolean(false);
        AtomicBoolean stopSynthesis = new AtomicBoolean(false);
        PipedInputStream pipeIn = null;
        try {
            PipedOutputStream pipeOut = new PipedOutputStream();
            // 先连接管道再启动合成，避免同步写入的实现撑满默认管道而阻塞
            pipeIn = new PipedInputStream(pipeOut, 1024 * 1024) {
                @Override
                public synchronized int read(byte[] bytes, int off, int len) throws IOException {
                    int count = super.read(bytes, off, len);
                    if (count == -1) {
                        inputEof.set(true);
                    }
                    return count;
                }
            };
            // 合成线程同时写入播放管道与 PCM 缓冲：管道供实时推送（背压控制），缓冲供实时反馈
            ThreadUtil.execute(() -> {
                try {
                    TtsResult result = ttsClient.process(say, new TeeOutputStream(pipeOut, pcmBuffer));
                    synthesis.set(result);
                    if (result != null && result.future() != null) {
                        // process 可能晚于播放端退出才返回，仍需取消迟到的结果。
                        if (stopSynthesis.get() || session.isClosed()) {
                            result.cancel();
                        }
                        result.future().join();
                    }
                } catch (Exception e) {
                    TtsResult result = synthesis.get();
                    if (session.isClosed() || e instanceof CancellationException
                            || (result != null && result.future() != null && result.future().isCancelled())) {
                        log.debug("播放结束后停止 TTS[播放内容={}]==>>{}", say, e.getMessage());
                    } else {
                        log.error("TTS 合成异常[播放内容={}]==>>{}", say, e.getMessage());
                    }
                } finally {
                    IoUtil.close(pipeOut);
                }
            });
            session.pump(pipeIn, ttsClient.getSampleRate(), interruptible);
        } catch (IOException e) {
            log.error("播放语音失败[播放内容={}]==>>{}", say, e.getMessage());
            return null;
        } finally {
            // 先停止生产者，再关闭读管道。正常 EOF 时不要取消尚在完成收尾的 future。
            if (!inputEof.get() || session.isClosed() || Thread.currentThread().isInterrupted()) {
                stopSynthesis.set(true);
                TtsResult result = synthesis.get();
                if (result != null && result.future() != null && !result.future().isDone()) {
                    result.cancel();
                }
            }
            IoUtil.close(pipeIn);
        }
        return pcmBuffer.toByteArray();
    }

    /**
     * 通过会话开始 ASR 识别
     * <br />
     * 通道音频经监听器投喂到 WAV 写入端，封装后通过管道送入 ASR 引擎，
     * 数据格式与 WAV 文件一致，AsrClient 实现无需感知音频来源。
     *
     * @param session 实时媒体流会话
     * @return ASR 异步结果句柄
     */
    private AsrResult startRecognize(MediaStreamSession session) throws InterruptedException {
        AsrClient asrClient = asrClient();
        if (asrClient == null) {
            log.error("ASR 识别失败，ASR 客户端为空不可用，请检查ASR初始化程序");
            return null;
        }
        stopAsr(session);
        PipedOutputStream pipeOut = new PipedOutputStream();
        PipedInputStream pipeIn;
        try {
            pipeIn = new PipedInputStream(pipeOut, 512 * 1024);
        } catch (IOException e) {
            throw new IllegalStateException("创建 ASR 管道失败", e);
        }
        try {
            asrSink = new WavStreamWriter(pipeOut, AudioSocketProtocol.SAMPLE_RATE, 1, 16);
        } catch (IOException e) {
            throw new IllegalStateException("写入 WAV 头失败", e);
        }
        // 通道音频实时投喂 ASR
        Consumer<byte[]> feed = pcm -> {
            WavStreamWriter writer = asrSink;
            if (writer == null) {
                return;
            }
            try {
                writer.write(pcm);
            } catch (IOException e) {
                // ASR 侧已关闭管道（识别结束），停止投喂
                stopAsr(session);
            }
        };
        asrFeedListener = feed;
        session.addRawAudioListener(feed);
        AsrResult result = asrClient.process(pipeIn);
        // 识别完成后主动关闭写入端，让 ASR 侧收到 EOF
        result.future().whenComplete((r, t) -> stopAsr(session));
        return result;
    }

    /**
     * 停止 ASR 投喂（向 ASR 侧发送 EOF）并移除通道音频监听
     *
     * @param session 实时媒体流会话
     */
    private void stopAsr(MediaStreamSession session) {
        WavStreamWriter sink = asrSink;
        if (sink != null) {
            asrSink = null;
            IoUtil.close(sink);
        }
        Consumer<byte[]> feed = asrFeedListener;
        if (feed != null) {
            asrFeedListener = null;
            session.removeRawAudioListener(feed);
        }
    }

    /**
     * 实时流收号
     * <br />
     * 播放提示音后，通过媒体流中的 DTMF 帧接收用户按键
     *
     * @param session 实时媒体流会话
     * @param say     播放内容
     * @param end     结束字符
     * @param timeout 超时时间（毫秒），<=0 表示不超时
     * @return 收号内容，未收到返回 null
     */
    private String streamReceived(MediaStreamSession session, String say, String end, long timeout) {
        String content = null;
        try {
            log.info("播放收号=={}", say);
            realtimeData(true, playVoice(session, say, false), say);
            LinkedBlockingQueue<Character> digits = new LinkedBlockingQueue<>();
            session.setDtmfListener(digits::offer);
            try {
                long deadline = timeout > 0 ? System.currentTimeMillis() + timeout : Long.MAX_VALUE;
                StringBuilder sb = new StringBuilder();
                // 结束符为 # 时累积多位数字（对齐 getData 语义），否则首个按键即返回（对齐 getOption 语义）
                boolean accumulate = Fc.equalsValue(end, "#");
                while (!isHangup()) {
                    long remaining = deadline - System.currentTimeMillis();
                    if (remaining <= 0) {
                        break;
                    }
                    Character digit = digits.poll(Math.min(remaining, 1000L), TimeUnit.MILLISECONDS);
                    if (digit == null) {
                        continue;
                    }
                    if (Fc.equalsValue(end, CharUtil.toString(digit))) {
                        break;
                    }
                    sb.append(digit);
                    if (!accumulate) {
                        break;
                    }
                }
                content = !sb.isEmpty() ? sb.toString() : null;
            } finally {
                session.setDtmfListener(null);
            }
        } catch (InterruptedException e) {
            thread.interrupt();
            log.warn("电话挂断了...中断线程");
        }

        realtimeData(false, null, content);
        return content;
    }

    /**
     * 实时流录音识别：全双工音频流，TTS 播报与用户语音接收同时进行，
     * 用户说话立即打断播报（barge-in，纯 Java 侧控制，无需 AMI），全程无磁盘文件中转。
     *
     * @param session         实时媒体流会话
     * @param say             播报内容，为空代表不播放
     * @param asrIdle         长时间无ASR
     * @param asrNoInterrupts 识别不打断的内容
     * @return 识别内容
     */
    private String streamRadio(MediaStreamSession session, String say, AsrIdle asrIdle, List<AsrNoInterrupt> asrNoInterrupts) {
        // 累积用户语音 PCM，识别完成后随结果一并输出（与 ASR 投喂监听器并存）
        ByteArrayOutputStream pcmBuffer = new ByteArrayOutputStream();
        Consumer<byte[]> pcmListener = pcm -> pcmBuffer.write(pcm, 0, pcm.length);
        session.addRawAudioListener(pcmListener);
        try {
            // 用户语音实时送入 ASR
            AsrResult result = startRecognize(session);
            if (result == null) {
                log.error("ASR返回结果为空，请检查ASR初始化程序");
                return StringPool.EMPTY;
            }

            // 标识是否播完了
            AtomicBoolean isVoiceEnd = new AtomicBoolean(false);
            // 记录停止播放时间
            AtomicLong voiceStopTime = new AtomicLong(0);

            if (Fc.notNull(asrIdle)) {
                result.noDataReference().set(ms -> {
                    // 已经播放完了，但是等了规定时间用户还不说话，就提示
                    if (isVoiceEnd.get() && !result.isStarted() && voiceStopTime.get() > 0 && DateUtil.spendMs(voiceStopTime.get()) > asrIdle.idleDuration().toMillis()) {
                        if (Fc.isNotBlank(asrIdle.idleSay())) {
                            realtimeData(true, playVoice(session, asrIdle.idleSay(), true), asrIdle.idleSay());
                        }
                        // 播放一次就不用重复播了
                        result.noDataReference().set(null);
                    }
                });
            }

            AtomicBoolean isSayInterrupt = new AtomicBoolean(true);

            if (Fc.isNotEmpty(asrNoInterrupts)) {
                isSayInterrupt.set(false);
                result.dataReference().set(message -> {
                    if (Fc.isNotBlank(message)) {
                        // 去掉标点符号
                        String realTimeSay = message.replaceAll("[^\\p{L}\\p{N}]", "");

                        boolean isMatch = asrNoInterrupts.stream().anyMatch(asrNoInterrupt -> {
                            if (asrNoInterrupt.isPrecise()) {
                                return Fc.equalsValue(realTimeSay, asrNoInterrupt.say());
                            } else {
                                return realTimeSay.contains(asrNoInterrupt.say());
                            }
                        });

                        if (isMatch) {
                            // 匹配成功代表这些话不能被打断
                            return false;
                        } else {
                            // 如果都不匹配，代表需要打断
                            isSayInterrupt.set(true);
                            return true;
                        }
                    }
                    return false;
                });
            }

            // 不播放内容就不需要监控
            if (Fc.isNotBlank(say)) {
                // 后台线程播放（主线程等待识别结果）
                ThreadUtil.execute(() -> {
                    log.info("播放内容=={}", say);
                    realtimeData(true, playVoice(session, say, true), say);
                    isVoiceEnd.set(true);
                    voiceStopTime.set(System.currentTimeMillis());
                });

                // 监控线程：识别到说话立即打断播放（全双工流天然支持，无需 AMI 干预）
                ThreadUtil.execute(() -> {
                    while (!isHangup() && !result.isDone() && session.isPlaying()) {
                        if (result.isStarted() && isSayInterrupt.get()) {
                            log.info("识别到说话了，进行停止播放==>>{}", channel.getName());
                            session.stopPlay();
                            break;
                        }
                        ThreadUtil.sleep(20);
                    }
                });
            } else {
                isVoiceEnd.set(true);
                voiceStopTime.set(System.currentTimeMillis());
            }

            String str = result.getResult();
            log.info("识别录音={}", str);
            realtimeData(false, pcmBuffer.toByteArray(), str);
            return Fc.notNull(str) ? str : "";
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("线程断了，可能是电话挂断了==>>{}", e.getMessage());
        } catch (ExecutionException e) {
            log.error("实时流识别异常==>>{}", ExceptionUtil.stacktraceToString(e));
        } finally {
            // 释放本次识别占用的会话资源
            stopAsr(session);
            session.removeRawAudioListener(pcmListener);
            session.stopPlay();
        }

        return "";
    }

    public void clear() {
        if (!cleared.compareAndSet(false, true)) {
            return;
        }
        agiHangupEventManager.removeAgi(getUniqueId());
        agiHangupEventManager.unregisterHangupCallback(getUniqueId());

        // 关闭实时媒体流会话
        MediaStreamSession session;
        synchronized (streamLock) {
            session = streamSession;
            streamSession = null;
        }
        if (session != null) {
            stopAsr(session);
            closeResource(session);
        }
        AsrClient asr;
        TtsClient tts;
        synchronized (clientLock) {
            asr = asrClient;
            tts = ttsClient;
            asrClient = null;
            ttsClient = null;
        }
        closeResource(tts);
        closeResource(asr);
        boolean interrupted = Thread.interrupted();
        try {
            awaitStreamExecution();
        } catch (IllegalStateException e) {
            log.warn("通话资源已关闭，但媒体应用未确认退出[通道={}]", getUniqueId());
        } finally {
            if (interrupted) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private static void closeResource(AutoCloseable resource) {
        if (resource == null) {
            return;
        }
        try {
            resource.close();
        } catch (Exception e) {
            log.warn("通话资源释放失败[type={}, error={}]", resource.getClass().getSimpleName(), e.getClass().getSimpleName());
        }
    }

    /**
     * 分流输出流：写入的数据同步分发到两个目标流（播放管道 + PCM 缓冲）
     */
    private static class TeeOutputStream extends OutputStream {

        private final OutputStream playPipe;
        private final OutputStream pcmBuffer;

        private TeeOutputStream(OutputStream playPipe, OutputStream pcmBuffer) {
            this.playPipe = playPipe;
            this.pcmBuffer = pcmBuffer;
        }

        @Override
        public void write(int b) throws IOException {
            playPipe.write(b);
            pcmBuffer.write(b);
        }

        @Override
        public void write(byte[] b, int off, int len) throws IOException {
            playPipe.write(b, off, len);
            pcmBuffer.write(b, off, len);
        }

        @Override
        public void flush() throws IOException {
            playPipe.flush();
            pcmBuffer.flush();
        }

        @Override
        public void close() throws IOException {
            // 仅关闭播放管道触发 EOF，PCM 缓冲保留完整数据供实时反馈
            playPipe.close();
        }
    }

}
