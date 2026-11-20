package com.qidiangk.smart.voice.realtime.remoteagent;

import com.qidiangk.smart.voice.realtime.RealtimeCallSession;
import com.qidiangk.smart.voice.realtime.SessionSignal;
import com.qidiangk.smart.voice.realtime.media.RealtimeMedia;
import lombok.extern.slf4j.Slf4j;
import com.qidiangk.smart.voice.asterisk.agi.fastagi.support.AgiSupport;

import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * customize 媒体策略，音频不经 JVM 直达 LiveKit，阻塞桥接结束即通话结束。
 *
 * @author mr.g
 */
@Slf4j
public class CustomizeRemoteMedia implements RealtimeMedia {

    private static final byte[] EMPTY = new byte[0];

    private final CustomizeRoomDialer dialer;
    /** 是否已执行过阻塞桥接（{@link #awaitSignal} 仅 AGI 主循环单线程调用，volatile 仅为可见性保险）。 */
    private volatile boolean bridged = false;

    public CustomizeRemoteMedia(CustomizeRoomDialer dialer) {
        this.dialer = Objects.requireNonNull(dialer, "CustomizeRemoteMedia 缺拨号器");
    }

    @Override
    public SessionSignal awaitSignal(RealtimeCallSession session, long timeout, TimeUnit unit) throws InterruptedException {
        if (!bridged) {
            bridged = true;
            // 阻塞整通：AGI 主循环在此把 caller 桥进 LiveKit 房间，期间控制线程（独立）经 WS/中继驱动对话；
            // Dial(...,g) 返回=桥接结束（caller 挂机 / LiveKit SIP 腿被拆 / 转人工触发）。
            try {
                dialer.bridge();
            } catch (InterruptedException ie) {
                // 挂机时框架中断 AGI 线程：上抛，交 Runner 主循环按中断收尾（不吞中断）
                throw ie;
            } catch (Exception e) {
                log.warn("[CustomizeMedia] 桥接 Dial 异常(按通话结束收敛): {}", e.toString());
            }
            // 拆 SIP 腿会先结束 Dial，控制线程随后才暂停模型并投递 TRANSFER。
            SessionSignal pending = dialer.isTransferring()
                    ? session.takeSignal(timeout, unit)
                    : session.takeSignal(0, TimeUnit.MILLISECONDS);
            return pending != null ? pending : SessionSignal.OVER;
        }
        // 桥接已返回后的兜底等待（正常主循环已在 OVER 处 break，此处仅防重复进入时仍遵循信号语义）
        return session.takeSignal(timeout, unit);
    }

    // ─────────────────── 音频不经 JVM：以下媒体能力对 customize 均 no-op／空值（见类 javadoc）；仅留档 drain 转接 §6.4 归档汇聚点 ───────────────────

    @Override
    public void prepare(AgiSupport support) {
        // no-op：无 AudioSocket，音频不经 JVM
    }

    @Override
    public void startPlayback(String channelName) {
        // no-op：下行播放由 LiveKit→SIP 直达 caller
    }

    @Override
    public void attachUserAudio(Consumer<byte[]> listener) {
        // no-op：用户音频由 Python 直采上送 smart-voice-agent，不经 JVM
    }

    @Override
    public void detachUserAudio() {
        // no-op
    }

    @Override
    public void feedBotAudio(byte[] pcm) {
        // no-op：模型音频不经 JVM 投喂
    }

    @Override
    public void archiveBotAudio(byte[] pcm) {
        // no-op：模型音频由 Python 直放不经 JVM；轮次 PCM 经 WS 二进制帧由会话侧直写归档汇聚点（§6.4）
    }

    @Override
    public byte[] drainBotAudio() {
        CustomizePcmArchive archive = dialer.pcmArchive();
        return (archive != null) ? archive.drainBot() : EMPTY;
    }

    @Override
    public void archiveUserAudio(byte[] pcm) {
        // no-op：用户音频由 Python 直采上送不经 JVM；轮次 PCM 经 WS 二进制帧由会话侧直写归档汇聚点（§6.4）
    }

    @Override
    public byte[] drainUserAudio() {
        CustomizePcmArchive archive = dialer.pcmArchive();
        return (archive != null) ? archive.drainUser() : EMPTY;
    }

    @Override
    public boolean isPlaying() {
        return false;
    }

    @Override
    public boolean isBotAudioPlaying() {
        // customize 在途判定由 jar responseGenerating（协议驱动）承担，JVM 侧无音频播放
        return false;
    }

    @Override
    public void interrupt() {
        // no-op：打断经控制协议 cmd.cancel_response，JVM 侧无音频可清
    }

    @Override
    public void stopPlayback() {
        // no-op
    }

    @Override
    public long getPlayedBytes() {
        return 0L;
    }

    @Override
    public long getDroppedBytes() {
        return 0L;
    }

    @Override
    public long getDroppedFrames() {
        return 0L;
    }

    @Override
    public boolean isSessionClosed() {
        return false;
    }

    @Override
    public boolean isUserArchiveIncomplete() {
        CustomizePcmArchive archive = dialer.pcmArchive();
        return archive != null && archive.isUserIncomplete();
    }

    @Override
    public boolean isBotArchiveIncomplete() {
        CustomizePcmArchive archive = dialer.pcmArchive();
        return archive != null && archive.isBotIncomplete();
    }

    @Override
    public void suspend() {
        // §7.2 step4：转人工暂停——委派拨号器只拆已登记的 LiveKit SIP peer leg，令阻塞 Dial(...,g) 返回，
        // 保留 caller/AGI/房间/agent；拨号器同时置转接态，会话 close() 据此保留房间而非释放（供恢复期复用）。
        dialer.suspendForTransfer();
    }

    @Override
    public void resume(AgiSupport support) {
        // §7.3 step4：回切 AI——复位桥接标志，使下一次 awaitSignal 重新执行阻塞 Dial 把 caller 桥进（复用/重派/重建的）房间；
        // 并清转接态复位 hasRoom()/close() 语义。房间复用/重派/重建的抉择由新代次会话 connect() 依健康探测决定，本策略不介入。
        // support 为同一 caller 通道上下文（拨号器构造期已持有），无需重新绑定。
        bridged = false;
        dialer.clearTransferring();
    }

    @Override
    public void close() {
        // §7.4 L487：per-call 终结幂等释放。覆盖「人工段 caller 挂机」——此时 jar 已 closeModel()（无活动会话），
        // 转人工期保留的房间/派发/中继只能由本保证钩子经拨号器释放，杜绝泄漏；正常终结路径与会话 close() 幂等重叠（best-effort）。
        dialer.release();
    }
}
