package com.qidiangk.smart.voice.realtime.media;

import com.k2fsa.sherpa.onnx.DenoisedAudio;
import com.k2fsa.sherpa.onnx.OfflineSpeechDenoiserModelConfig;
import com.k2fsa.sherpa.onnx.OfflineSpeechDenoiserVoxLockModelConfig;
import com.k2fsa.sherpa.onnx.OnlineSpeechDenoiser;
import com.k2fsa.sherpa.onnx.OnlineSpeechDenoiserConfig;
import lombok.extern.slf4j.Slf4j;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * VoxLock 目标说话人提取器（防旁人打断，模型无关）。
 *
 * <p>置于 {@link SpeakerGate#offer} 上游：把 8k 电话 PCM 升采样到 16k，经 VoxLock
 * （REAL-TSE causal BSRNN，int8 ONNX，sherpa-onnx JNI）流式提取注册主叫、屏蔽旁人/AI 回声，
 * 再降采样回 8k 交给门控。门控逻辑零改动，收到的已是主叫音频。
 *
 * <p>注册：AI 空闲（playing 为假）且有声（能量门限）时采集主叫语音，攒够 3s 后台初始化 denoiser；
 * 注册前/不可用时直通兜底，不断流。每通一个实例（stream 状态独立），模型进程级共享。
 */
@Slf4j
public final class VoxLockExtractor implements AutoCloseable {
    private static final int IN_RATE = 8000;
    private static final int VL_RATE = 16000;
    private static final int ENROLL_SAMPLES = 3 * VL_RATE;
    private static final double ENROLL_RMS = 0.05;

    private final BooleanSupplier playing;
    private final Path enrollModel;
    private final Path chunkModel;
    private final ArrayDeque<Float> out = new ArrayDeque<>();
    private final java.util.concurrent.ArrayBlockingQueue<float[]> pending = new java.util.concurrent.ArrayBlockingQueue<>(50);
    private final List<float[]> enroll = new ArrayList<>();
    private int enrollN;
    private volatile long lastPlayingTrueAt;
    private int silentStreak;
    private final java.util.concurrent.atomic.AtomicBoolean enrolling = new java.util.concurrent.atomic.AtomicBoolean();
    private volatile OnlineSpeechDenoiser denoiser;
    private volatile boolean disabled;
    private volatile boolean closed;

    public VoxLockExtractor(Path modelDir, BooleanSupplier playing) {
        this.playing = playing;
        this.enrollModel = modelDir.resolve("voxlock/voxlock_enroll.onnx");
        this.chunkModel = modelDir.resolve("voxlock/voxlock_chunk_int8.onnx");
        if (!java.nio.file.Files.isRegularFile(enrollModel) || !java.nio.file.Files.isRegularFile(chunkModel)) {
            log.warn("[VoxLock] 模型缺失，本通直通（旁人防护降级）: {}", modelDir);
            disabled = true;
        }
    }

    public boolean available() { return !disabled; }

    /** VoxLock 是否已注册激活（denoiser 就绪）：门控据此跳过 CAM++ 复核（纯 voxlock_only）。 */
    public boolean active() { return denoiser != null && !disabled && !closed; }

    /** 处理一帧 8k PCM：投递到工作线程推理，媒体线程不阻塞；取已就绪提取帧，未就绪直通保实时。 */
    public byte[] process(byte[] pcm) {
        if (disabled || closed || pcm == null || pcm.length < 2) { return pcm; }
        int n8 = pcm.length / 2;
        float[] x16 = upsample(pcm, n8);
        OnlineSpeechDenoiser den = denoiser;
        if (den == null) {
            boolean pl = playing.getAsBoolean();
            if (pl) { lastPlayingTrueAt = System.currentTimeMillis(); }
            // 注册避开播报结束后 600ms 回声尾，防 AI 音色污染
            boolean echoTail = System.currentTimeMillis() - lastPlayingTrueAt < 600;
            if (!enrolling.get() && !pl && !echoTail) {
                double r = rms(x16);
                // 跨句累积有声帧（同主叫全程）；单句常<3s，静音重置会导致永远攒不够
                if (r > ENROLL_RMS) {
                    enroll.add(x16);
                    enrollN += x16.length;
                }
                if (enrollN >= ENROLL_SAMPLES && enrolling.compareAndSet(false, true)) { initAsync(); }
            }
            return pcm;
        }
        // 异步 worker 推理：媒体线程零阻塞（同步 RTF>1 会累积滞后致后期打断慢）；
        // 输出不足补静音保持流一致（绝不混 raw）；队列满即失效开放
        if (!pending.offer(x16)) {
            log.info("[VoxLock] 推理积压(CPU不足)，降级直通");
            disabled = true;
            return pcm;
        }
        float[] y16 = new float[n8 * 2];
        synchronized (out) {
            for (int i = 0; i < y16.length; i++) { y16[i] = out.isEmpty() ? 0f : out.removeFirst(); }
        }
        return downsample(y16, n8);
    }

    /** 独立工作线程跑 VoxLock 推理；denoiser 释放权归本线程避免 close 竞态。 */
    private void runWorker() {
        OnlineSpeechDenoiser den = denoiser;
        try {
            while (!closed) {
                float[] x16;
                try { x16 = pending.poll(50, java.util.concurrent.TimeUnit.MILLISECONDS); }
                catch (InterruptedException e) { Thread.currentThread().interrupt(); return; }
                if (x16 == null || den == null) { continue; }
                try {
                    DenoisedAudio da = den.run(x16, VL_RATE);
                    float[] samples = da.getSamples();
                    if (rms(x16) > ENROLL_RMS && rms(samples) < 0.001) {
                        if (++silentStreak >= 20) {
                            log.info("[VoxLock] 提取持续静音(疑似注册污染)，降级直通防哑");
                            disabled = true;
                            return;
                        }
                    } else { silentStreak = 0; }
                    synchronized (out) {
                        for (float v : samples) { out.addLast(v); }
                        // out 上限 200ms：限制 worker 略慢时的站立滞后（原 1s 致 e2e +1s）
                        while (out.size() > 3200) { out.removeFirst(); }
                    }
                } catch (RuntimeException | LinkageError failure) {
                    log.warn("[VoxLock] 提取异常，降级直通", failure);
                    disabled = true;
                    return;
                }
            }
        } finally {
            if (den != null) { try { den.release(); } catch (RuntimeException ignored) { } }
        }
    }

    private void initAsync() {
        float[] sample = new float[ENROLL_SAMPLES];
        int pos = 0;
        for (float[] chunk : enroll) {
            int copy = Math.min(chunk.length, ENROLL_SAMPLES - pos);
            System.arraycopy(chunk, 0, sample, pos, copy);
            pos += copy;
            if (pos >= ENROLL_SAMPLES) { break; }
        }
        enroll.clear();
        enrollN = 0;
        Thread.ofVirtual().name("voxlock-enroll").start(() -> {
            File wav = null;
            try {
                wav = File.createTempFile("voxlock-enroll-", ".wav");
                writeWav(wav, sample);
                OfflineSpeechDenoiserVoxLockModelConfig vox = OfflineSpeechDenoiserVoxLockModelConfig.builder()
                        .setEnrollModel(enrollModel.toString()).setChunkModel(chunkModel.toString())
                        .setVoiceSample(wav.getAbsolutePath()).build();
                OfflineSpeechDenoiserModelConfig mc = OfflineSpeechDenoiserModelConfig.builder()
                        .setVoxlock(vox).setNumThreads(4).setProvider("cpu").build();
                OnlineSpeechDenoiser created = new OnlineSpeechDenoiser(OnlineSpeechDenoiserConfig.builder().setModel(mc).build());
                if (closed) { created.release(); }  // 构造期间通话已结束：立即释放，避免泄漏
                else {
                    denoiser = created;
                    Thread.ofVirtual().name("voxlock-worker").start(this::runWorker);
                    log.info("[VoxLock] 主叫注册完成，开始目标说话人提取");
                }
            } catch (RuntimeException | LinkageError | java.io.IOException failure) {
                log.error("[VoxLock] 注册失败，降级直通", failure);
                disabled = true;
            } finally {
                if (wav != null && !wav.delete()) { wav.deleteOnExit(); }
            }
        });
    }

    private static float[] upsample(byte[] pcm, int n8) {
        float[] x8 = new float[n8];
        for (int i = 0; i < n8; i++) {
            x8[i] = (short) ((pcm[2 * i] & 0xff) | (pcm[2 * i + 1] << 8)) / 32768f;
        }
        float[] x16 = new float[n8 * 2];
        for (int i = 0; i < n8; i++) {
            float next = i + 1 < n8 ? x8[i + 1] : x8[i];
            x16[2 * i] = x8[i];
            x16[2 * i + 1] = (x8[i] + next) * 0.5f;
        }
        return x16;
    }

    private static byte[] downsample(float[] x16, int n8) {
        byte[] pcm = new byte[n8 * 2];
        for (int i = 0; i < n8; i++) {
            float v = (x16[2 * i] + x16[2 * i + 1]) * 0.5f;
            short s = (short) Math.max(-32768, Math.min(32767, Math.round(v * 32768f)));
            pcm[2 * i] = (byte) (s & 0xff);
            pcm[2 * i + 1] = (byte) ((s >> 8) & 0xff);
        }
        return pcm;
    }

    private static double rms(float[] x) {
        double sum = 0;
        for (float v : x) { sum += v * v; }
        return Math.sqrt(sum / Math.max(1, x.length));
    }

    private static void writeWav(File file, float[] samples) throws java.io.IOException {
        int dataLen = samples.length * 2;
        ByteBuffer buf = ByteBuffer.allocate(44 + dataLen).order(ByteOrder.LITTLE_ENDIAN);
        buf.put("RIFF".getBytes()); buf.putInt(36 + dataLen); buf.put("WAVE".getBytes());
        buf.put("fmt ".getBytes()); buf.putInt(16); buf.putShort((short) 1); buf.putShort((short) 1);
        buf.putInt(VL_RATE); buf.putInt(VL_RATE * 2); buf.putShort((short) 2); buf.putShort((short) 16);
        buf.put("data".getBytes()); buf.putInt(dataLen);
        for (float v : samples) { buf.putShort((short) Math.max(-32768, Math.min(32767, Math.round(v * 32768f)))); }
        try (FileOutputStream fos = new FileOutputStream(file)) { fos.write(buf.array()); }
    }

    @Override
    public void close() {
        closed = true;
        // 不在此释放 denoiser：worker 可能仍在 den.run；由 runWorker finally 释放
        synchronized (out) { out.clear(); }
        enroll.clear();
        pending.clear();
    }
}