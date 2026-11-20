package com.qidiangk.smart.voice.asterisk.agi.fastagi.support;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.thread.ThreadUtil;
import cn.hutool.core.util.CharUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.extra.spring.SpringUtil;
import com.qidiangk.smart.voice.asterisk.media.AudioSocketConnection;
import com.qidiangk.smart.voice.asterisk.media.AudioSocketSessionManager;
import com.qidiangk.smart.voice.asterisk.media.MediaStreamSession;
import com.qidiangk.smart.voice.asterisk.properties.AsteriskMediaProperties;
import lombok.Getter;
import lombok.SneakyThrows;
import lombok.experimental.Accessors;
import lombok.extern.slf4j.Slf4j;
import org.asteriskjava.fastagi.AgiChannel;
import org.asteriskjava.fastagi.AgiRequest;
import top.jpower.core.util.utils.Fc;

import java.io.File;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * AGI 业务支撑基类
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
    private final AudioSocketSessionManager streamSessionManager = SpringUtil.getBean(AudioSocketSessionManager.class);

    /**
     * 实时媒体流会话（懒初始化，同一通话内复用）
     */
    private volatile MediaStreamSession streamSession;
    private volatile CompletableFuture<Void> streamExecution = CompletableFuture.completedFuture(null);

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

    public String received(String end) {
        return received(end, -1);
    }

    /**
     * 收号
     * <br />
     * 播放提示音后，通过媒体流中的 DTMF 帧接收用户按键
     *
     * @param end        结束字符
     * @param timeout    超时时间
     * @return 收号内容
     */
    public String received(String end, long timeout) {
        MediaStreamSession session = ensureStreamSession();
        if (session == null) {
            log.error("收号失败，媒体流会话不可用[通道={}]", getUniqueId());
            return null;
        }
        return streamReceived(session, end, timeout);
    }


    /**
     * 获取实时媒体流会话（懒建立，同一通话内复用）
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
     * 实时流收号
     * <br />
     * 播放提示音后，通过媒体流中的 DTMF 帧接收用户按键
     *
     * @param session 实时媒体流会话
     * @param end     结束字符
     * @param timeout 超时时间（毫秒），<=0 表示不超时
     * @return 收号内容，未收到返回 null
     */
    private String streamReceived(MediaStreamSession session, String end, long timeout) {
        String content = null;
        try {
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
            closeResource(session);
        }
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

}
