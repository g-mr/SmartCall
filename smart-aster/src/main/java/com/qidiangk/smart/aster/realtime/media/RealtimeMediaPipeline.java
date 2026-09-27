package com.qidiangk.smart.aster.realtime.media;

import lombok.extern.slf4j.Slf4j;
import top.jpower.core.asterisk.media.AudioPacer;
import top.jpower.core.asterisk.media.AudioSocketProtocol;
import top.jpower.core.asterisk.media.MediaStreamPlayer;
import top.jpower.core.asterisk.media.MediaStreamSession;
import top.jpower.core.util.utils.Fc;

import java.io.ByteArrayOutputStream;
import java.util.function.Consumer;

/**
 * 实时媒体流管道（通用媒体工具）
 * <br/>
 * 厂商中立的电话侧媒体处理组件，把“模型音频下行播放 + 用户音频留档 + 模型音频留档 + 打断”
 * 等与具体大模型无关的能力统一封装，任何端对端模型会话均可复用：
 * <ul>
 *   <li>模型音频下行：经 {@link AudioPacer} 匀速投喂至 {@link MediaStreamPlayer} 播放，
 *       框架负责重采样/分帧/节奏控制，无 WAV 落盘</li>
 *   <li>实时打断（Barge-in）：{@link #interrupt()} 清空待播缓冲与播放器队列、停止 TTS 播放</li>
 *   <li>音频留档：用户/模型音频均在内存累积，轮次结束由调用方取出（drain），全程无文件落盘</li>
 * </ul>
 * <br/>
 * <b>线程安全</b>：用户音频留档由媒体读取线程写入、会话控制线程取出（drain）；模型音频留档、
 * 播放与打断由会话控制线程串行访问；回切重建（{@link #rebind}）在 AGI 线程执行。跨线程访问的
 * 留档缓冲以 synchronized 保护，播放器 / 投喂器 / 媒体流会话引用为 volatile。
 *
 * @author mr.g
 */
@Slf4j
public class RealtimeMediaPipeline {

    /** 真实音频尾部余量窗口（ms）：投喂器清空后播放器仍在送最后几帧 */
    private static final long BOT_AUDIO_TAIL_MS = 200L;

    /**
     * 用户音频留档容量上限（字节）：约 20 秒 8kHz/16bit/单声道 PCM。
     * <br/>
     * 用户音频每帧都累积，仅在转写到达时 drain；若出现"有音频但 ASR 始终不返回转写"
     * （单向音频、持续线路噪声、VAD 误触发无有效语音），缓冲会随通话时长无界增长。
     * 超上限即整体丢弃最旧数据并告警，把单通电话的留档内存钉死在可控范围内。
     */
    private static final int USER_ARCHIVE_MAX_BYTES = 320_000;

    /**
     * 模型音频留档容量上限（字节）：约 60 秒 24kHz/16bit/单声道 PCM。
     * 单轮响应正常远小于此值，仅作异常长响应下的兜底防膨胀。
     */
    private static final int BOT_ARCHIVE_MAX_BYTES = 2_880_000;

    /**
     * 实时媒体流会话（AudioSocket 全双工音频流）
     * <br/>
     * 非 final：转人工期间框架会释放该会话（{@code EXEC Queue} 前必须先让出 AudioSocket），
     * 回切 AI 客服时由 {@link #rebind} 换成重建后的新会话
     */
    private volatile MediaStreamSession streamSession;
    /** 模型输出音频采样率（播放器源采样率） */
    private final int outputSampleRate;

    /** 模型音频流式播放器 */
    private volatile MediaStreamPlayer player;
    /** 匀速投喂器（模型 delta 突发到达 → 等时流输出） */
    private volatile AudioPacer pacer;

    /** 通道名（投喂线程命名用，随 {@link #startPlayback} 记录，重建播放链路时复用） */
    private volatile String channelName;
    /** 用户音频上送监听器（媒体流会话重建后需重新挂载，否则模型收不到用户语音） */
    private volatile Consumer<byte[]> userAudioListener;

    /** 当前这轮模型响应的音频缓冲（内存留档） */
    private final ByteArrayOutputStream botAudioBuffer = new ByteArrayOutputStream();
    /** 用户音频留档缓冲（内存累积，转写结果到达时取出上送） */
    private final ByteArrayOutputStream userAudioBuffer = new ByteArrayOutputStream();

    public RealtimeMediaPipeline(MediaStreamSession streamSession, int outputSampleRate) {
        this.streamSession = streamSession;
        this.outputSampleRate = outputSampleRate;
    }

    // ─────────────────────────── 下行播放 ───────────────────────────

    /**
     * 启动下行播放链路：创建播放器并启动匀速投喂器
     *
     * @param channelName 通道名（投喂线程命名用，同时记录以备媒体流会话重建时复用）
     */
    public void startPlayback(String channelName) {
        this.channelName = channelName;
        this.player = streamSession.createPlayer(outputSampleRate);
        this.pacer = new AudioPacer(outputSampleRate, AudioSocketProtocol.FRAME_MS, p -> player.write(p));
        this.pacer.start(channelName);
        log.debug("[RealtimeMedia] 播放器已创建, 源采样率={}Hz, 目标=8000Hz", outputSampleRate);
    }

    /**
     * 挂载用户音频上送监听器（媒体流会话重建时会自动重挂，调用方无需感知）
     */
    public void attachUserAudio(Consumer<byte[]> listener) {
        this.userAudioListener = listener;
        streamSession.addRawAudioListener(listener);
    }

    /**
     * 摘除用户音频上送监听器（会话收尾时调用，停止向已结束的模型连接投喂）
     */
    public void detachUserAudio() {
        Consumer<byte[]> listener = userAudioListener;
        userAudioListener = null;
        if (Fc.notNull(listener)) {
            streamSession.removeRawAudioListener(listener);
        }
    }

    /**
     * 重新绑定媒体流会话（转人工回切 AI 客服时调用）
     * <br/>
     * 排队期间框架释放了 AudioSocket 会话，回切时按新 UUID 重建；旧会话上的播放器、投喂器与音频监听器
     * 均已随会话关闭失效，故整体重建下行链路（停旧链路 → 切会话引用并清残留缓冲 → 重建播放器/投喂器 →
     * 重挂用户音频监听器）。投喂器不复用旧实例：{@link AudioPacer} 启动为一次性 CAS，重建可规避停止中的
     * 旧线程与新线程并发投喂。
     *
     * @param newSession 重建后的媒体流会话
     */
    public void rebind(MediaStreamSession newSession) {
        stopPlayback();
        this.streamSession = newSession;
        interrupt();
        synchronized (botAudioBuffer) {
            botAudioBuffer.reset();
        }
        synchronized (userAudioBuffer) {
            userAudioBuffer.reset();
        }
        startPlayback(channelName);
        Consumer<byte[]> listener = userAudioListener;
        if (Fc.notNull(listener)) {
            newSession.addRawAudioListener(listener);
        }
        log.info("[RealtimeMedia] 媒体流会话已重建, 播放链路与用户音频监听已重挂, channel={}", channelName);
    }

    /**
     * 投喂一块模型音频（进入匀速队列，由投喂器按节拍写播放器）
     */
    public void feedBotAudio(byte[] pcm) {
        if (Fc.notNull(pacer)) {
            pacer.offer(pcm);
        }
    }

    /**
     * 累积一块模型音频到留档缓冲（含被打断前已生成的部分）
     */
    public void archiveBotAudio(byte[] pcm) {
        if (Fc.notNull(pcm) && pcm.length > 0) {
            synchronized (botAudioBuffer) {
                if (botAudioBuffer.size() + pcm.length > BOT_ARCHIVE_MAX_BYTES) {
                    botAudioBuffer.reset();
                    log.warn("[RealtimeMedia] 模型音频留档超上限({}字节), 已清空防内存膨胀, channel={}",
                            BOT_ARCHIVE_MAX_BYTES, channelName);
                }
                botAudioBuffer.write(pcm, 0, pcm.length);
            }
        }
    }

    /**
     * 取出并清空当前轮次的模型音频留档数据
     */
    public byte[] drainBotAudio() {
        synchronized (botAudioBuffer) {
            byte[] data = botAudioBuffer.toByteArray();
            botAudioBuffer.reset();
            return data;
        }
    }

    /**
     * 是否有模型音频正在播放（播放器队列或开场语等 TTS 播放中）
     */
    public boolean isPlaying() {
        if (Fc.notNull(player) && !player.isIdle()) {
            return true;
        }
        return streamSession.isPlaying();
    }

    /**
     * 模型真实音频是否仍在下行播放（不含投喂器的静音补帧）：
     * 待投喂缓冲非空，或尾部余量窗口内刚投喂过真实音频帧
     * <br/>
     * {@link #isPlaying()} 因投喂器持续补静音帧几乎恒为 true，
     * 静默监控等需要判断“模型是否播完”的场景必须用本方法
     */
    public boolean isBotAudioPlaying() {
        AudioPacer p = pacer;
        if (Fc.notNull(p) && (!p.isEmpty() || System.currentTimeMillis() - p.getLastRealFrameAt() < BOT_AUDIO_TAIL_MS)) {
            return true;
        }
        return streamSession.isPlaying();
    }

    /**
     * 实时打断（Barge-in）：清空待播缓冲与播放器未播队列，停止 TTS 播放，即刻停止输出
     */
    public void interrupt() {
        if (Fc.notNull(pacer)) {
            pacer.clear();
        }
        if (Fc.notNull(player)) {
            player.clearQueue();
        }
        streamSession.stopPlay();
    }

    /**
     * 停止下行播放链路：停止投喂器与播放器
     */
    public void stopPlayback() {
        if (Fc.notNull(pacer)) {
            pacer.stop();
        }
        if (Fc.notNull(player)) {
            player.stop();
        }
    }

    /**
     * 关闭媒体流会话（挂机退化路径）：
     * 断开 AudioSocket 连接使 Asterisk 退出 EXEC AudioSocket 应用，释放被其占用的 AGI 命令通道
     */
    public void closeStreamSession() {
        streamSession.close();
    }

    // ─────────────────────────── 用户音频留档 ───────────────────────────

    /**
     * 累积一块用户音频到留档缓冲（8kHz 16位单声道 PCM，仅存档）
     */
    public void archiveUserAudio(byte[] pcm) {
        if (Fc.notNull(pcm) && pcm.length > 0) {
            synchronized (userAudioBuffer) {
                if (userAudioBuffer.size() + pcm.length > USER_ARCHIVE_MAX_BYTES) {
                    userAudioBuffer.reset();
                    log.warn("[RealtimeMedia] 用户音频留档超上限({}字节, 疑似长时间无转写), 已清空防内存膨胀, channel={}",
                            USER_ARCHIVE_MAX_BYTES, channelName);
                }
                userAudioBuffer.write(pcm, 0, pcm.length);
            }
        }
    }

    /**
     * 取出并清空用户音频留档数据（与转写文本对应的一段语音）
     */
    public byte[] drainUserAudio() {
        synchronized (userAudioBuffer) {
            byte[] data = userAudioBuffer.toByteArray();
            userAudioBuffer.reset();
            return data;
        }
    }

    // ─────────────────────────── 诊断统计 ───────────────────────────

    /** 投喂器已写入播放器的字节数（对账用） */
    public long getPlayedBytes() {
        return Fc.notNull(pacer) ? pacer.getPlayedBytes().get() : 0;
    }

    /** 投喂器写入被拒绝丢弃的字节数（诊断丢字用） */
    public long getDroppedBytes() {
        return Fc.notNull(pacer) ? pacer.getDroppedBytes().get() : 0;
    }

    /** 投喂器写入被拒绝丢弃的帧数（诊断丢字用） */
    public long getDroppedFrames() {
        return Fc.notNull(pacer) ? pacer.getDroppedFrames().get() : 0;
    }

    /** 媒体流会话是否已关闭 */
    public boolean isSessionClosed() {
        return streamSession.isClosed();
    }
}
