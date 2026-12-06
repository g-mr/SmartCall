package com.qidiangk.smart.voice.realtime.media;

import com.k2fsa.sherpa.onnx.SileroVadModelConfig;
import com.k2fsa.sherpa.onnx.Vad;
import com.k2fsa.sherpa.onnx.VadModelConfig;
import com.qidiangk.smart.voice.realtime.model.GatedRealtimeModel;
import com.qidiangk.smart.voice.realtime.model.RealtimeModelSession;
import com.qidiangk.smart.voice.realtime.model.RealtimeSessionConfig;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.LongFunction;
import java.util.function.UnaryOperator;

@Slf4j
public final class SpeakerGate implements AutoCloseable {
    private static final int FRAME_BYTES = 320;
    private static final int FRAME_MS = 20;
    private static final int RATE = 16_000;
    private static final int MAX_FRAMES = 250;
    private static final int VAD_STEP = 512;
    private static final int VAD_CONTEXT = 64;
    private static final byte[] SILENCE = new byte[FRAME_BYTES];
    private static final Map<Path, Boolean> VERIFIED = new java.util.concurrent.ConcurrentHashMap<>();

    private enum Decision { DIRECT, HOLD, ACCEPTED, REJECTED }

    private static final class Segment {
        final float[] head = new float[3 * RATE];
        final ArrayDeque<Frame> held = new ArrayDeque<>();
        int samples;
        int totalSamples;
        int quiet;
        long onset;
        long token;
        long inputOffset = -1;
        volatile long wireStart = -1;
        boolean crossed;
        boolean ended;
        boolean early;
        volatile Decision decision;
    }

    private record Frame(byte[] pcm, int validBytes, Segment segment, long expires, boolean replay) {
        Frame(byte[] pcm, int validBytes) { this(pcm, validBytes, null, 0, false); }
        Frame forSegment(Segment owner) { return new Frame(pcm, validBytes, owner, expires, replay); }
        Frame replayed(long deadline) { return new Frame(pcm, validBytes, segment, deadline, true); }
    }

	private final RealtimeModelSession model;
	private final GatedRealtimeModel transport;
	private final boolean coordinated;
    private final BooleanSupplier playing;
    private final LongFunction<CompletionStage<Boolean>> interrupt;
    private final UnaryOperator<byte[]> resample;
    private final Consumer<byte[]> archive;
    private final Consumer<String> fault;
    private final LinkedBlockingDeque<Runnable> input = new LinkedBlockingDeque<>(MAX_FRAMES + 8);
    private final ArrayBlockingQueue<Frame> output = new ArrayBlockingQueue<>(MAX_FRAMES);
    private final Object upstreamLock = new Object();
    private final AtomicBoolean failed = new AtomicBoolean();
    private final Vad vad;
    private final float activation;
    private final float deactivation;
    private final int localSilenceSamples;
    private final int minSpeechSamples;

    private final Thread analyser;
    private final Thread sender;
    private final float[] vadWindow = new float[VAD_STEP + VAD_CONTEXT];
    private final byte[] partial = new byte[FRAME_BYTES];
    private final ArrayDeque<Frame> prefix = new ArrayDeque<>();
    private final LinkedBlockingDeque<Segment> recentSegments = new LinkedBlockingDeque<>(32);
    private volatile boolean closed;
    private volatile boolean bypassed;
    private volatile int submittedSilence;
    private volatile long submittedMs;
    private volatile long lastIngress;
    private int partialBytes;
    private int vadLength = VAD_CONTEXT;
    private int speechSamples;
    private long lastBusy;
    private boolean busy;
    private volatile boolean tailRequired;
    private Segment segment;

	public static SpeakerGate open(Path directory, RealtimeSessionConfig config, RealtimeModelSession model,
								   boolean coordinated, BooleanSupplier playing,
								   LongFunction<CompletionStage<Boolean>> interrupt,
                                   UnaryOperator<byte[]> resample, Consumer<byte[]> archive, Consumer<String> fault) {
        Map<?, ?> runtime = section(config.getRuntimeConfig(), "speaker_gate");
		if (Boolean.FALSE.equals(runtime.get("enabled"))) { return null; }
		return new SpeakerGate(directory, config, runtime, model, coordinated, playing, interrupt, resample, archive, fault);
    }

	private SpeakerGate(Path directory, RealtimeSessionConfig config, Map<?, ?> runtime, RealtimeModelSession model,
						boolean coordinated, BooleanSupplier playing,
						LongFunction<CompletionStage<Boolean>> interrupt,
                        UnaryOperator<byte[]> resample, Consumer<byte[]> archive, Consumer<String> fault) {
        this.model = model;
		this.transport = model instanceof GatedRealtimeModel gated ? gated : null;
		this.coordinated = coordinated;
        this.playing = playing;
        this.interrupt = interrupt;
        this.resample = resample;
        this.archive = archive;
        this.fault = fault;
        Map<?, ?> vadOptions = section(config.getRuntimeConfig(), "vad");
        activation = config.getTurnDetectionThreshold() == null ? 0.5f : config.getTurnDetectionThreshold().floatValue();
        deactivation = number(vadOptions.get("deactivation_threshold"), 0.35).floatValue();
        localSilenceSamples = (config.getSilenceDurationMs() == null ? 500 : config.getSilenceDurationMs()) * 16;
        minSpeechSamples = number(vadOptions.get("min_speech_duration_ms"), 50).intValue() * 16;
        Vad detector = null;
		try {
			Path silero = verify(directory.resolve("silero_vad.onnx"),
					"a4a068cd6cf1ea8355b84327595838ca748ec29a25bc91fc82e6c299ccdc5808");
			var sileroConfig = SileroVadModelConfig.builder().setModel(silero.toString()).setThreshold(activation)
					.setWindowSize(VAD_STEP).build();
			detector = new Vad(VadModelConfig.builder().setSampleRate(RATE).setNumThreads(1).setDebug(false)
					.setSileroVadModelConfig(sileroConfig).build());
		} catch (IOException | RuntimeException | LinkageError failure) {
			log.error("Speaker gate unavailable. Using provider interruption for this call", failure);
        }
        vad = detector;
        analyser = Thread.ofVirtual().name("speaker-gate").start(this::analyse);
        sender = Thread.ofVirtual().name("speaker-uplink").start(this::send);
    }

    public boolean effective() { return vad != null && !bypassed; }

    public boolean isDirectAt(long audioMs) {
        if (audioMs < 0) { return false; }
        Segment match = null;
        long smallestGap = 251;
        for (Segment seen : recentSegments) {
            long start = seen.wireStart;
            if (start < 0) { continue; }
            long gap = Math.abs(audioMs - start);
            if (gap == smallestGap) { match = null; }
            if (gap >= smallestGap) { continue; }
            match = seen;
            smallestGap = gap;
        }
        return match != null && match.decision == Decision.DIRECT;
    }

    public void offer(byte[] pcm) {
        if (closed || failed.get()) { return; }
        lastIngress = System.nanoTime();
        if (!input.offerLast(() -> normalize(pcm))) {
            // 背压非致命：丢最旧帧腾位再试，仍满则丢本帧；绝不因积压 fail 整通
            input.pollFirst();
            input.offerLast(() -> normalize(pcm));
        }
    }

    private void analyse() {
        try {
            while (!closed && !failed.get()) {
                Runnable next = input.pollFirst(FRAME_MS, TimeUnit.MILLISECONDS);
                if (next != null) {
                    next.run();
                } else if (lastIngress != 0 && elapsed(lastIngress) >= 60) {
                    if (partialBytes > 0) { flushPartial(); }
                    if (segment != null && !segment.ended && elapsed(lastIngress) * 16 >= localSilenceSamples) {
                        end(segment);
                    }
                }
                if (segment != null && segment.decision == Decision.HOLD
                        && !segment.ended && elapsed(segment.onset) >= 2200) {
                    accept(segment);
                }
            }
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        } catch (RuntimeException | LinkageError exception) {
            log.error("Speaker gate analysis failed", exception);
            fail("uplink_gate_failure");
        } finally {
            if (vad != null) { vad.release(); }
        }
    }

    private void normalize(byte[] pcm) {
        for (int offset = 0; offset < pcm.length; ) {
            int copy = Math.min(FRAME_BYTES - partialBytes, pcm.length - offset);
            System.arraycopy(pcm, offset, partial, partialBytes, copy);
            partialBytes += copy;
            offset += copy;
            if (partialBytes == FRAME_BYTES) { flushPartial(); }
        }
    }

    private void flushPartial() {
        Frame frame = new Frame(Arrays.copyOf(partial, FRAME_BYTES), partialBytes);
        Arrays.fill(partial, (byte) 0);
        partialBytes = 0;
        if (effective()) {
            try {
                consume(frame);
                return;
            } catch (LinkageError | IllegalStateException failure) {
                log.error("Speaker gate inference unavailable. Using local interruption for the rest of this call", failure);
                bypassed = true;
                if (segment != null && segment.decision == Decision.HOLD) { accept(segment); }
                segment = null;
                prefix.clear();
            }
        }
        enqueue(frame);
    }

    private void consume(Frame frame) {
        long now = System.nanoTime();
		boolean live = playing.getAsBoolean() || (transport != null && transport.hasPendingGeneration());
        if (live) { lastBusy = now; }
        boolean protectedAudio = live || (lastBusy != 0 && elapsed(lastBusy) < 200);
        if (!busy && protectedAudio && segment != null && segment.decision == Decision.DIRECT) {
			hold(segment, true);
            accept(segment);
        }
        if (busy && !protectedAudio && segment != null && segment.decision == Decision.HOLD
                && segment.samples >= RATE / 5 && !segment.early) {
            segment.early = true;
            accept(segment);
        }
        busy = protectedAudio;
        float[] samples = samples(frame.pcm());
        Segment prior = segment;
        for (float sample : samples) {
            vadWindow[vadLength++] = sample;
            if (vadLength != vadWindow.length) { continue; }
            float probability = vad.compute(vadWindow);
            System.arraycopy(vadWindow, VAD_STEP, vadWindow, 0, VAD_CONTEXT);
            vadLength = VAD_CONTEXT;
            vadStep(probability, now);
        }
        Segment active = segment == null ? prior : segment;
        if (active == null) {
            if (!busy) { enqueue(frame); }
            else { prefix.addLast(frame); }
            if (prefix.size() > 3) { prefix.removeFirst(); }
            return;
        }
        if (!active.ended) { active.totalSamples += samples.length; }
        if (!active.ended && active.samples < active.head.length) {
            int count = Math.min(samples.length, active.head.length - active.samples);
            System.arraycopy(samples, 0, active.head, active.samples, count);
            active.samples += count;
        }
        switch (active.decision) {
            case DIRECT, ACCEPTED -> enqueue(frame.forSegment(active));
            case HOLD -> {
                if (active.held.size() >= MAX_FRAMES) { fail("uplink_gate_backlog"); }
                else { active.held.addLast(frame.forSegment(active)); }
            }
            case REJECTED -> { }
        }
        if (active.decision == Decision.HOLD && !active.ended) { judge(active); }
    }

    private void vadStep(float probability, long now) {
        if (segment == null && probability >= activation) {
            if ((speechSamples += VAD_STEP) < minSpeechSamples) { return; }
            Segment fresh = new Segment();
            fresh.onset = now - TimeUnit.MILLISECONDS.toNanos((speechSamples - VAD_STEP) / 16);
            fresh.inputOffset = Math.max(0, submittedMs - speechSamples / 16);
            fresh.decision = Decision.DIRECT;
            if (busy) {
				hold(fresh, false);
                for (Frame earlier : prefix) {
                    fresh.held.addLast(earlier.forSegment(fresh));
                    float[] samples = samples(earlier.pcm());
                    System.arraycopy(samples, 0, fresh.head, fresh.samples, samples.length);
                    fresh.samples += samples.length;
                    fresh.totalSamples += samples.length;
                }
                // 不立即 accept：由 judge 在有声≥200ms 时接受（对齐 Python min_duration，避免瞬时噪声误打断）
            } else {
                tailRequired = true;
            }
            prefix.clear();
            segment = fresh;
            if (!recentSegments.offerLast(fresh)) {
                recentSegments.pollFirst();
                recentSegments.offerLast(fresh);
            }
        } else if (segment == null) {
            speechSamples = 0;
        } else {
            segment.quiet = probability >= deactivation ? 0 : segment.quiet + VAD_STEP;
            if (segment.quiet >= localSilenceSamples) { end(segment); }
        }
    }

	private void hold(Segment candidate, boolean crossed) {
        candidate.decision = Decision.HOLD;
		candidate.token = coordinated ? transport.responseToken() : 0;
        candidate.crossed = crossed;
    }

    private void judge(Segment candidate) {
        // 纯 voxlock_only：VoxLock 上游已提取主叫，VAD 有声即接受（与 Python 一致，低打断延迟）；
        // VoxLock 未激活时同样接受（等同关闭防旁人打断，直通普通打断）。
        int voiced = candidate.totalSamples - candidate.quiet;
        if (voiced >= RATE / 5) { accept(candidate); }
    }

    private void end(Segment candidate) {
        candidate.ended = true;
        segment = null;
        speechSamples = 0;
        if (candidate.decision == Decision.HOLD) {
            accept(candidate);
        } else if (candidate.decision == Decision.DIRECT) {
            tailRequired = true;
        }
        if (candidate.decision == Decision.ACCEPTED) { tailRequired = true; }
    }

    private void accept(Segment candidate) {
        if (candidate.decision != Decision.HOLD) { return; }
        candidate.decision = Decision.ACCEPTED;
        log.debug("Speaker gate accepted, token={}, sinceOnsetMs={}", candidate.token, elapsed(candidate.onset));
        boolean active = playing.getAsBoolean() || (transport != null && transport.hasPendingGeneration());
        if (!active) {
            for (Frame frame : candidate.held) { queue(frame); }
            candidate.held.clear();
            tailRequired = true;
            return;
        }
        if (!coordinated) {
            // Audio 非协调：仅真实主叫抢话（段能量高）才本地打断；残余回声低能量不打断（防自伤 AI 回复）
            if (headRms(candidate) > 0.08) { interrupt.apply(candidate.token); }
            for (Frame frame : candidate.held) { queue(frame); }
            candidate.held.clear();
            tailRequired = true;
            return;
        }
        // 协调(Omni)抢话：先确认取消旧响应再放行持有帧，避免旧响应继续播；不做 barriers 隔离
        interrupt.apply(candidate.token).whenComplete((ready, failure) -> control(() -> {
            for (Frame frame : candidate.held) { queue(frame); }
            candidate.held.clear();
            tailRequired = true;
        }));
    }

    private static double headRms(Segment s) {
        int n = Math.min(s.samples, s.head.length);
        double sum = 0;
        for (int i = 0; i < n; i++) { double v = s.head[i]; sum += v * v; }
        return Math.sqrt(sum / Math.max(1, n));
    }

    private void enqueue(Frame frame) { queue(frame); }

    private void queue(Frame frame) {
        if (!output.offer(frame)) { fail("uplink_send_backlog"); }
    }

    private void control(Runnable callback) {
        if (!closed && !failed.get() && !input.offerFirst(callback)) { fail("uplink_control_backlog"); }
    }

    private void send() {
        try {
            while (!closed && !failed.get()) {
                long tick = System.nanoTime();
				if (transport != null && transport.needsIsolationSilence()) {
                    if (!submit(new Frame(SILENCE, 0))) { return; }
					if (transport.needsIsolationSilence() && !submit(new Frame(SILENCE, 0))) { return; }
                } else if (!output.isEmpty()) {
                    Frame next = output.poll();
                    if (next != null && !submit(next)) { return; }
                    if (next != null && (next.replay() || output.size() > 1)) {
                        Frame following = output.poll();
                        if (following != null && !submit(following)) { return; }
                    }
                } else if (tailRequired && lastIngress != 0 && elapsed(lastIngress) >= 60
						&& submittedSilence < vendorSilenceFrames()) {
                    if (!submit(new Frame(SILENCE, 0))) { return; }
                }
                long delay = TimeUnit.MILLISECONDS.toNanos(FRAME_MS) - (System.nanoTime() - tick);
                if (delay > 0) { TimeUnit.NANOSECONDS.sleep(delay); }
            }
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        } catch (RuntimeException failure) {
            log.error("Speaker gate uplink failed", failure);
            fail("uplink_send_failure");
        }
    }

	private int vendorSilenceFrames() {
		int silenceMs = transport != null ? transport.serverSilenceMs() : 800;
		return (silenceMs + 100 + FRAME_MS - 1) / FRAME_MS;
	}

    private boolean submit(Frame frame) {
        synchronized (upstreamLock) {
            return submitLocked(frame);
        }
    }

    private boolean submitLocked(Frame frame) {
        if (closed || failed.get()) { return false; }
        if (frame.segment() != null && frame.segment().decision == Decision.REJECTED) { return true; }
        byte[] pcm = resample.apply(frame.pcm());
        long bytesPerFrame = (pcm.length + 2L) / 3 * 4 + 128;
        boolean sendOk = !coordinated || transport.sendAudioFrame(pcm);
		if ((transport != null && transport.queuedAudioBytes() > MAX_FRAMES * bytesPerFrame)
                || (frame.expires() != 0 && System.nanoTime() > frame.expires())
				|| !sendOk) {
            log.warn("[SpeakerGate] uplink submit failed, backlog={}, expired={}, sendOk={}",
                    transport != null && transport.queuedAudioBytes() > MAX_FRAMES * bytesPerFrame,
                    frame.expires() != 0 && System.nanoTime() > frame.expires(), sendOk);
            fail("uplink_send_backlog");
            return false;
        }
		if (!coordinated) { model.appendAudio(pcm); }
        submittedMs += FRAME_MS;
        if (frame.segment() != null && frame.segment().wireStart < 0) { frame.segment().wireStart = submittedMs - FRAME_MS; }
        if (frame.validBytes() != 0) { archive.accept(Arrays.copyOf(frame.pcm(), frame.validBytes())); }
        if (frame.validBytes() == 0 || isSilence(frame.pcm())) { submittedSilence++; }
        else { submittedSilence = 0; }
        return true;
    }

    private void fail(String reason) {
        if (!closed && failed.compareAndSet(false, true)) { fault.accept(reason); }
    }

    @Override
    public void close() {
        closed = true;
        analyser.interrupt();
        sender.interrupt();
        input.clear();
        output.clear();
    }

    private static boolean isSilence(byte[] pcm) {
        for (int i = 0; i < pcm.length; i += 2) {
            int sample = (short) ((pcm[i] & 255) | pcm[i + 1] << 8);
            if (Math.abs(sample) > 150) { return false; }
        }
        return true;
    }

    private static float[] samples(byte[] pcm) {
        float[] result = new float[pcm.length];
        for (int i = 0; i < pcm.length; i += 2) {
            float value = (short) ((pcm[i] & 255) | pcm[i + 1] << 8) / 32768.0f;
            result[i] = value;
            result[i + 1] = value;
        }
        return result;
    }

    private static Path verify(Path model, String sha256) throws IOException {
        Path absolute = model.toAbsolutePath().normalize();
        if (!VERIFIED.containsKey(absolute)) {
            try (var source = Files.newInputStream(absolute)) {
                var hash = MessageDigest.getInstance("SHA-256");
                byte[] block = new byte[16384];
                for (int count; (count = source.read(block)) >= 0; ) { hash.update(block, 0, count); }
                if (!HexFormat.of().formatHex(hash.digest()).equals(sha256)) {
                    throw new IOException("Speaker model checksum mismatch: " + absolute);
                }
                VERIFIED.put(absolute, true);
            } catch (NoSuchAlgorithmException failure) {
                throw new IllegalStateException(failure);
            }
        }
        return absolute;
    }

    private static long elapsed(long from) { return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - from); }

    private static Map<?, ?> section(Map<?, ?> values, String key) {
        return values != null && values.get(key) instanceof Map<?, ?> map ? map : Map.of();
    }

    private static Number number(Object value, Number fallback) { return value instanceof Number n ? n : fallback; }
}
