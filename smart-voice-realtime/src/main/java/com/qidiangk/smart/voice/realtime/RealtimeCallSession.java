package com.qidiangk.smart.voice.realtime;

import cn.hutool.core.thread.ThreadUtil;
import com.qidiangk.smart.voice.realtime.remoteagent.CustomizeRealtimeSession;
import com.qidiangk.smart.voice.realtime.SessionEvent.BotAudio;
import com.qidiangk.smart.voice.realtime.SessionEvent.BotAudioDone;
import com.qidiangk.smart.voice.realtime.SessionEvent.BotTranscript;
import com.qidiangk.smart.voice.realtime.SessionEvent.Dtmf;
import com.qidiangk.smart.voice.realtime.SessionEvent.FunctionCall;
import com.qidiangk.smart.voice.realtime.SessionEvent.GreetingCheck;
import com.qidiangk.smart.voice.realtime.SessionEvent.HangupRequested;
import com.qidiangk.smart.voice.realtime.SessionEvent.IdleTick;
import com.qidiangk.smart.voice.realtime.SessionEvent.ModelClosed;
import com.qidiangk.smart.voice.realtime.SessionEvent.ModelError;
import com.qidiangk.smart.voice.realtime.SessionEvent.ModelReconnected;
import com.qidiangk.smart.voice.realtime.SessionEvent.ResponseCreated;
import com.qidiangk.smart.voice.realtime.SessionEvent.ResponseDone;
import com.qidiangk.smart.voice.realtime.SessionEvent.Resumed;
import com.qidiangk.smart.voice.realtime.SessionEvent.SessionConfigured;
import com.qidiangk.smart.voice.realtime.SessionEvent.SessionStart;
import com.qidiangk.smart.voice.realtime.SessionEvent.AudioHoldRequested;
import com.qidiangk.smart.voice.realtime.SessionEvent.SkillInstruct;
import com.qidiangk.smart.voice.realtime.SessionEvent.SkillInstructQueued;
import com.qidiangk.smart.voice.realtime.SessionEvent.SkillSpeak;
import com.qidiangk.smart.voice.realtime.SessionEvent.SkillSpeakQueued;
import com.qidiangk.smart.voice.realtime.SessionEvent.TransferRequested;
import com.qidiangk.smart.voice.realtime.SessionEvent.UserFinal;
import com.qidiangk.smart.voice.realtime.SessionEvent.UserSpeechStarted;
import com.qidiangk.smart.voice.realtime.SessionEvent.UserSpeechStopped;
import com.qidiangk.smart.voice.realtime.SessionEvent.UserTranscript;
import com.qidiangk.smart.voice.realtime.function.FunctionCallHandler;
import com.qidiangk.smart.voice.realtime.function.FunctionCallLedger;
import com.qidiangk.smart.voice.realtime.function.FunctionCallResult;
import com.qidiangk.smart.voice.realtime.intercept.TurnScope;
import com.qidiangk.smart.voice.realtime.intercept.TurnDecisionLease;
import java.time.Duration;
import com.qidiangk.smart.voice.realtime.function.FunctionCallRequest;
import com.qidiangk.smart.voice.realtime.intercept.RealtimeCallControl;
import com.qidiangk.smart.voice.realtime.intercept.RealtimeDigitReceiver;
import com.qidiangk.smart.voice.realtime.intercept.RealtimeSpeaker;
import com.qidiangk.smart.voice.realtime.intercept.RealtimeTurnInterceptor;
import com.qidiangk.smart.voice.realtime.intercept.TurnContext;
import com.qidiangk.smart.voice.realtime.media.RealtimeMedia;
import com.qidiangk.smart.voice.realtime.media.SpeakerGate;
import com.qidiangk.smart.voice.realtime.media.VoxLockExtractor;
import com.qidiangk.smart.voice.realtime.record.RealtimeCallRecorder;
import com.qidiangk.smart.voice.realtime.record.RealtimeCallRecorder.*;
import com.qidiangk.smart.voice.realtime.model.ExecutionMode;
import com.qidiangk.smart.voice.realtime.model.GatedRealtimeModel;
import com.qidiangk.smart.voice.realtime.model.RealtimeModelAdapter;
import com.qidiangk.smart.voice.realtime.model.PreparedModelListener;
import com.qidiangk.smart.voice.realtime.model.RealtimeModelSession;
import com.qidiangk.smart.voice.realtime.model.RealtimeSessionConfig;
import com.qidiangk.smart.voice.realtime.model.RealtimeSessionListener;
import com.qidiangk.smart.voice.realtime.transfer.TransferOutcome;
import com.qidiangk.smart.voice.realtime.transfer.TransferRequest;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import com.qidiangk.smart.voice.asterisk.agi.fastagi.support.AgiSupport;
import com.qidiangk.smart.voice.asterisk.agi.fastagi.support.AgiHangupController;
import top.jpower.core.util.utils.Fc;

import java.io.ByteArrayOutputStream;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 单通实时通话的运行时状态与会话事件编排，作为模型通信与媒体流处理之间的厂商中立桥接层。
 *
 * @author mr.g
 */
@Slf4j
public class RealtimeCallSession
		implements RealtimeSessionListener, RealtimeSpeaker, RealtimeCallControl, RealtimeDigitReceiver {
	public static final String REALTIME_CHANNEL_VAR = "SMART_REALTIME_SESSION";

	/** 开场仲裁等待窗口（ms）：窗口内用户已开口则不强行播报开场语 */
	private static final long GREETING_ARBITRATION_MS = 500L;
	/** 结束语播报最长等待（ms），超时兜底挂机 */
	private static final long CLOSING_MAX_WAIT_MS = 15_000L;
	/** 转人工播报最长等待（ms），超时兜底强制转接 */
	private static final long TRANSFER_ANNOUNCE_MAX_WAIT_MS = 15_000L;
	/** 断线后重建模型的最长等待时间，覆盖厂商 SDK 的连接及配置握手。 */
	private static final long MODEL_RECONNECT_TIMEOUT_SECONDS = 10L;

	/** 缓存音频固定格式：24kHz、16 位、单声道 s16le PCM */
	private static final int CACHED_PCM_SAMPLE_RATE = 24_000;
	/** 缓存音频投喂分块：20ms 一块（24000Hz × 2 字节 × 20ms = 960 字节） */
	private static final int CACHED_PCM_CHUNK_BYTES = CACHED_PCM_SAMPLE_RATE * 2 * 20 / 1000;
	/** 单段缓存音频上限（约 60 秒）：超限退化为模型朗读，杜绝异常大块撑爆内存 */
	private static final int CACHED_PCM_MAX_BYTES = CACHED_PCM_SAMPLE_RATE * 2 * 60;
	/** 缓存播放完成估算的尾部余量（ms）：投喂器写完最后一帧后播放器仍在送出的窗口 */
	private static final long CACHED_PLAYBACK_TAIL_MS = 200L;
	/** 留痕种类：系统替换（缓存音频） */
	private static final String CACHED_KIND_REPLACE = "CACHED";
	/** 留痕种类：保留候选（缓冲音频） */
	private static final String CACHED_KIND_BUFFER = "BUFFER";

	/** 全局共享延迟调度池，仅用于开场仲裁等一次性延迟投递 */
	private static final ScheduledExecutorService DELAY_SCHEDULER = ThreadUtil.createScheduledExecutor(2);
	/** 厂商关闭及终结钩子的虚拟线程池 */
	private static final ExecutorService LIFECYCLE_TASKS = new java.util.concurrent.ThreadPoolExecutor(
			0, 64, 60, TimeUnit.SECONDS, new java.util.concurrent.SynchronousQueue<>(),
			Thread.ofVirtual().name("realtime-lifecycle-", 0).factory());
	/** 复用的心跳事件（不可变，可安全共享） */
	private static final IdleTick IDLE_TICK = new IdleTick();

	// 不可变依赖

	private final RealtimeModelAdapter adapter;
	private final RealtimeSessionConfig config;
	private final AgiSupport support;
	private final RealtimeMedia pipeline;
	private final List<RealtimeTurnInterceptor> interceptors;
	private final List<FunctionCallHandler> functionHandlers;
	private final AgiHangupController hangupController;
	private final RealtimeCallRecorder recorder;
	private final AtomicBoolean shutdown = new AtomicBoolean();
	private final AtomicBoolean started = new AtomicBoolean();
	private final AtomicBoolean runnerClaimed = new AtomicBoolean();

	/** 电话输入统一为 8k，插件只声明模型格式；有状态转换器由本通电话独占。 */
	private volatile com.qidiangk.smart.voice.asterisk.media.PcmResampler inputResampler;
	private final Path speakerModels;
	private volatile SpeakerGate speakerGate;
	private volatile VoxLockExtractor voxLockExtractor;
	private volatile boolean gatedModelInputReady;
	private final java.util.concurrent.CompletableFuture<Void> termination = new java.util.concurrent.CompletableFuture<>();

	private record ManagedTransfer(TransferRequest request,
			java.util.concurrent.CompletableFuture<TransferOutcome> result) {
	}

	private final AtomicReference<ManagedTransfer> managedTransfer = new AtomicReference<>();
	private final java.util.Set<java.util.concurrent.CompletableFuture<TransferOutcome>> queuedManagedTransfers = java.util.concurrent.ConcurrentHashMap
			.newKeySet();
	private final FunctionCallLedger toolCalls = new FunctionCallLedger(DELAY_SCHEDULER, 30_000);
	private volatile TurnDecisionLease decisionLease;
	private long decisionDeadlineNanos;
	@Getter
	private final String sessionId = java.util.UUID.randomUUID().toString();
	@Getter
	private volatile long generation;
	private volatile java.util.concurrent.ScheduledFuture<?> greetingTask;
	@Getter
	private final TurnContext turnContext;
	@Getter
	private final String channelName;

	/** 单线程控制事件循环：控制面状态的唯一读写线程 */
	private final ExecutorService control;

	// 跨线程状态

	/** 会话阶段（FSM 单一状态源，迁移一律 CAS） */
	private final AtomicReference<SessionPhase> phase = new AtomicReference<>(SessionPhase.CONVERSING);
	/** 模型会话（绑定/拆除时同步；媒体线程 onUserAudio 只读快照） */
	private volatile RealtimeModelSession modelSession;
	private volatile PreparedModelListener modelListener;
	private final java.util.concurrent.atomic.AtomicLong queuedAudioBytes = new java.util.concurrent.atomic.AtomicLong();
	/** 用户最后一句话（控制线程写，外部可能读，volatile） */
	private volatile String lastUserText = "";
	/** 巡检心跳器（控制线程与 AGI 线程都可能启停，volatile；转人工回切时换新实例） */
	private volatile RealtimeIdleMonitor ticker;
	/**
	 * 与 AGI 主线程交接的信号队列：终止投递 OVER，转人工投递 TRANSFER，模型重连投递 RECONNECT。
	 * AGI 线程阻塞消费，据此执行必须占用通道的 {@code Queue()} 与收尾。
	 */
	private final BlockingQueue<SessionSignal> signals = new LinkedBlockingQueue<>(2);
	/** 待执行的转人工请求（控制线程投递，AGI 主线程取出即认领，天然防重复执行） */
	private final AtomicReference<TransferRequest> transferRequest = new AtomicReference<>();

	/** 收号按键队列（媒体线程/控制协议上行投递，收号业务线程阻塞消费） */
	private final BlockingQueue<Character> digitQueue = new LinkedBlockingQueue<>();
	/** 是否正在收号（仅收号期间缓存按键，避免非收号期按键滞留） */
	private volatile boolean digitCollecting;
	/** 收号期间语音丢弃日志只打一次 */
	private volatile boolean collectAudioDropLogged;
	/** 当前收号结束键（命中即停播并结束收号） */
	private volatile String receiveEndKey;
	/** 结束键已命中（等待环立即退出） */
	private volatile boolean receiveEndHit;
	/** 最近一次按键时间（收号超时按空闲计时，按键归零） */
	private volatile long receiveLastKeyAt;

	// 控制面状态（仅控制线程读写，普通字段）

	/** 当前模型响应是否已被终止（打断/关键字拦截/技能抢断）：终止后丢弃在途音频 */
	private boolean interrupted;
	/** 关键字拦截待取消标记：转写早于 response.created 到达时置位，响应到达即取消 */
	private boolean pendingIntercept;
	/** 模型是否正在生成响应（response.created → response.done） */
	private volatile boolean responseGenerating;
	private volatile boolean speakerResponsePending;
	/** 用户是否正在说话（speech_started → speech_stopped） */
	private boolean userSpeaking;
	/** 接通后用户是否已先开口（开场仲裁：先说则不强行播报开场语） */
	private boolean userSpokeFirst;
	/**
	 * 下一轮 response.created 是否由系统/技能播报（speakText/speakInstruction）注入。
	 * 该类响应非真实对话轮次，其 response.done 跳过 afterTurn（beforeTurn 亦跳过）。
	 */
	private volatile boolean systemSpeechArmed;
	/** 当前正在生成的响应是否为系统/技能播报轮次（created 时自 systemSpeechArmed 转入，done 后复位） */
	private boolean currentResponseSystemDriven;

	/**
	 * customize 控制面关联标识（仅控制线程读写；端对端厂商恒为 null，所有 emit* 据此整体跳过，零行为变化）。
	 * turnReqId／turnUtteranceId 来自 turn.user_final，currentResponseId 来自 response.created，
	 * 供 turn.decision／response.accepted／playback_gate 回显，匹配 Python 侧的阻塞等待。
	 */
	private String turnReqId;
	private String turnUtteranceId;
	private String currentResponseId;
	private boolean turnClaimed;

	/** 当前这轮模型应答文本（responseDone 发布后立即清空，收敛大对象生命周期） */
	private String botText = "";
	/** 当前这轮模型音频留档（WAV 封装，responseDone 发布后立即置空） */
	private byte[] botAudio;

	/** 响应序号（response.created 递增，诊断用） */
	private long responseSeq;
	/** 本轮已接收的模型音频字节数（对账用） */
	private long receivedBytes;
	/** 本轮开始时的已投喂字节快照（对账用） */
	private long playedSnapshot;
	/** 本轮开始时的累计丢弃字节快照（对账用：与 done 时刻的差值即本轮真实丢弃量） */
	private long droppedSnapshot;

	/** 连续静默次数（用户开口应答后清零） */
	private int idleCount;
	/** 本通电话已完成的转人工次数 */
	private int transferCount;
	/** 会话启动事件已处理，区分建连失败与通话中的模型故障。 */
	private boolean sessionStartHandled;
	/** 每通电话只允许一次模型重连，连续故障时及时收尾。 */
	private boolean modelReconnectAttempted;
	/** 最近一次活动时间（ms），任一方活跃即刷新 */
	private long lastActivityAt = System.currentTimeMillis();
	/** 进入 CLOSING 的时间（ms），0 代表未进入 */
	private long closingStartedAt;
	/** 已收到结束语响应的完成事件，本地播放队列可能仍待排空。 */
	private boolean closingResponseDone;

	/** 转人工播报过渡态：待执行的转接请求（播完/超时兜底后由 finishAnnounceAndTransfer 取出执行；仅控制线程读写） */
	private TransferRequest pendingTransfer;
	/** 进入 TRANSFER_ANNOUNCING 的时间（ms），绝对超时兜底用 */
	private long announceStartedAt;
	/** TRANSFER_ANNOUNCING 阶段是否已观测到播报开始（据此判定"已播完"） */
	private boolean announceBusySeen;

	// 技能播报时序控制（仅控制线程读写）

	/**
	 * 音频保持截止时间（ms），0=无保持。
	 * MODEL 规则异步判定期间暂停投喂模型音频：判定命中则丢弃缓冲直接播技能音频，超时则释放缓冲正常播放。
	 */
	private long audioHoldUntil;
	/** 预置扣留（转写前为当前这句的回答垫的窗口）：最终转写到达时由正式判定接管，不得丢弃。 */
	private volatile boolean audioHoldPrearm;
	/** 音频保持期间的 PCM 缓冲（不投喂给 pacer，仅控制线程访问无需同步） */
	private final ByteArrayOutputStream audioHoldBuffer = new ByteArrayOutputStream();
	/**
	 * 待执行的队列化播报（AFTER_TURN 顺延型）：模型音频仍在播时入队，播完后由巡检心跳触发执行。
	 * 用户打断（barge-in）或新轮次开始时清空。
	 */
	private Runnable pendingQueuedSpeak;

	// 缓存音频独立播放（控制线程读写；关闭/挂机可跨线程认领）

	/** 缓存播放序号（每次新播放 +1）：done 事件按序号认领，旧 done 因序号不符失效 */
	private final java.util.concurrent.atomic.AtomicLong cachedPlaybackSeq = new java.util.concurrent.atomic.AtomicLong();
	/** 当前在播的缓存播放（null=无）：停止/完成以 getAndSet(null)／CAS 认领，保证只收尾一次 */
	private final AtomicReference<CachedPlayback> activeCachedPlayback = new AtomicReference<>();

	/** 一段缓存音频的独立播放（playbackId 与候选 responseSeq 无关，不占用候选序号） */
	private record CachedPlayback(long playbackId, String kind, String label, String text, byte[] pcm,
			long startedAt, long etaAt) {
	}

	public RealtimeCallSession(RealtimeModelAdapter adapter, RealtimeSessionConfig config, AgiSupport support,
			RealtimeMedia pipeline, List<RealtimeTurnInterceptor> interceptors,
			List<FunctionCallHandler> functionHandlers, Map<String, Object> sessionVars,
			AgiHangupController hangupController, RealtimeCallRecorder recorder) {
		this(adapter, config, support, pipeline, interceptors, functionHandlers, sessionVars, hangupController,
				recorder, Path.of("/models"));
	}

	public RealtimeCallSession(RealtimeModelAdapter adapter, RealtimeSessionConfig config, AgiSupport support,
			RealtimeMedia pipeline,
			List<RealtimeTurnInterceptor> interceptors,
			List<FunctionCallHandler> functionHandlers,
			Map<String, Object> sessionVars,
			AgiHangupController hangupController, RealtimeCallRecorder recorder, Path speakerModels) {
		this.adapter = adapter;
		this.config = config.copy();
		// 注入稳定会话标识（跨 generation 不变）：customize 控制面以 config.getSessionId() 为逻辑键
		// （WS 绑定／中继频道／LiveKit dispatch metadata／envelope.sessionId），须与本会话 sessionId 及归属目录
		// 登记一致；端对端厂商忽略此字段。放在 copy() 之后——copy 是深拷贝，会丢弃宿主未设的值。
		this.config.setSessionId(this.sessionId);
		this.support = support;
		this.pipeline = pipeline;
		this.speakerModels = speakerModels;
		this.hangupController = java.util.Objects.requireNonNull(hangupController);
		this.recorder = java.util.Objects.requireNonNull(recorder);
		this.channelName = support.channel().getName();
		this.interceptors = interceptors.stream()
				.sorted(Comparator.comparingInt(RealtimeTurnInterceptor::order)).toList();
		this.functionHandlers = List.copyOf(functionHandlers);
		this.turnContext = new TurnContext(this.config, channelName);
		// 通话开始时间注入（技能时长类规则的唯一计时起点）
		this.turnContext.setStartedAt(System.currentTimeMillis());
		// 会话建立期固定变量统一注入上下文属性（attr 内置 null 守卫）
		if (Fc.isNotEmpty(sessionVars)) {
			sessionVars.forEach(this.turnContext::attr);
		}
		// 每通电话独占一根守护线程作为控制事件循环
		this.control = new java.util.concurrent.ThreadPoolExecutor(1, 1, 0, TimeUnit.MILLISECONDS,
				new java.util.concurrent.ArrayBlockingQueue<>(512), r -> {
					Thread t = new Thread(r, "realtime-ctl-" + channelName);
					t.setDaemon(true);
					return t;
				});
	}

	// 事件投递（任意线程调用，只入队不阻塞）

	private void post(SessionEvent event) {
		post(generation, event);
	}

	private void post(long sourceGeneration, SessionEvent event) {
		if (isOver() || generation != sourceGeneration) {
			return;
		}
		long bytes = event instanceof BotAudio audio ? audio.pcm().length : 0;
		if (queuedAudioBytes.addAndGet(bytes) > 1_048_576) {
			queuedAudioBytes.addAndGet(-bytes);
			forceHangup();
			return;
		}
		try {
			control.execute(() -> {
				queuedAudioBytes.addAndGet(-bytes);
				if (generation == sourceGeneration) {
					dispatch(event);
				}
			});
		} catch (RejectedExecutionException rejected) {
			queuedAudioBytes.addAndGet(-bytes);
			if (!isOver()) {
				forceHangup();
			}
		}
	}

	private void dispatch(SessionEvent event) {
		try {
			handle(event);
		} catch (Throwable t) {
			// 必须 catch Throwable：任一事件异常都不得终止控制循环，否则整通电话失去编排
			log.warn("[Realtime] 控制事件处理异常, event={}, channel={}==>>{}",
					event.getClass().getSimpleName(), channelName, t.getMessage(), t);
		}
	}

	/** 控制线程串行分派：此处访问的所有控制面字段都无需同步（单线程独占） */
	private void handle(SessionEvent e) {
		SessionPhase current = phase.get();
		if (current == SessionPhase.TERMINATED) {
			return;
		}
		if (current == SessionPhase.RECONNECTING && !(e instanceof ModelReconnected)) {
			return;
		}
		if (e instanceof ResponseCreated c) {
			handleResponseCreated(c.reqId(), c.responseId(), c.utteranceId(), c.system());
		} else if (e instanceof BotAudio a) {
			handleBotAudio(a.pcm());
		} else if (e instanceof BotAudioDone d) {
			if (matchesResponse(d.responseId())) {
				handleBotAudioDone();
			}
		} else if (e instanceof BotTranscript t) {
			if (matchesResponse(t.responseId())) {
				botText = t.text();
				turnContext.setBotText(t.text());
				turnContext.appendDialogue("客服", t.text());
			}
		} else if (e instanceof ResponseDone d) {
			if (matchesResponse(d.responseId())) {
				handleResponseDone(d.truncated());
			}
		} else if (e instanceof UserSpeechStarted speech) {
			handleUserSpeechStarted(speech.audioStartMs());
		} else if (e instanceof UserSpeechStopped) {
			speakerResponsePending = true;
			userSpeaking = false;
			lastActivityAt = System.currentTimeMillis();
		} else if (e instanceof Dtmf d) {
			onDtmf(d.digit());
		} else if (e instanceof UserTranscript t) {
			handleUserTranscript(t.text());
		} else if (e instanceof UserFinal f) {
			handleUserFinal(f.reqId(), f.utteranceId(), f.text());
		} else if (e instanceof SessionConfigured c) {
			log.debug("[Realtime] 会话配置已生效, 服务端输出采样率={}, channel={}", c.outputSampleRate(), channelName);
		} else if (e instanceof SessionEvent.ModelEventsHandled processed) {
			processed.action().run();
		} else if (e instanceof FunctionCall f) {
			handleFunctionCall(f.request());
		} else if (e instanceof ModelError err) {
			if (!err.reconnectable() || !requestModelReconnect(err.message())) {
				handleTermination("模型出错", err.message());
			}
		} else if (e instanceof ModelClosed c) {
			handleTermination("模型连接关闭", "code=" + c.code() + ", reason=" + c.reason());
		} else if (e instanceof IdleTick) {
			handleIdleTick();
		} else if (e instanceof SessionStart) {
			if (turnContext.getScope() == null) {
				newScope();
			}
			forEachInterceptor(i -> i.onSessionStart(turnContext));
			startTicker();
			sessionStartHandled = true;
		} else if (e instanceof GreetingCheck) {
			handleGreetingCheck();
		} else if (e instanceof SkillSpeak s) {
			if (current != SessionPhase.CONVERSING) {
				return;
			}
			// 音频保持期间收到技能播报（MODEL 规则命中）：丢弃缓冲，取消模型响应，播放技能音频
			if (audioHoldUntil > 0) {
				releaseAudioHoldInternal(true);
			}
			pendingQueuedSpeak = null;
			suppressModelResponse();
			speakText(s.text(), true);
		} else if (e instanceof SkillInstruct s) {
			if (current != SessionPhase.CONVERSING) {
				return;
			}
			if (audioHoldUntil > 0) {
				releaseAudioHoldInternal(true);
			}
			pendingQueuedSpeak = null;
			suppressModelResponse();
			speakInstruction(s.instruction(), s.fallbackText());
		} else if (e instanceof SkillSpeakQueued s) {
			if (current == SessionPhase.CONVERSING) {
				handleSkillSpeakQueued(s.text());
			}
		} else if (e instanceof SkillInstructQueued s) {
			if (current == SessionPhase.CONVERSING) {
				handleSkillInstructQueued(s.instruction(), s.fallbackText());
			}
		} else if (e instanceof SessionEvent.SkillSpeakCachedPcm s) {
			if (current == SessionPhase.CONVERSING) {
				handleCachedPcm(s.pcm24kMono16(), s.text(), s.label(), true);
			}
		} else if (e instanceof SessionEvent.SkillSpeakBufferPcm s) {
			if (current == SessionPhase.CONVERSING) {
				handleCachedPcm(s.pcm24kMono16(), s.text(), s.label(), false);
			}
		} else if (e instanceof SessionEvent.CachedPlaybackDone d) {
			finishCachedPlayback(d.playbackId());
		} else if (e instanceof AudioHoldRequested h) {
			handleAudioHoldRequested(h.timeoutMs(), h.prearm());
		} else if (e instanceof SessionEvent.AudioHoldReleased r) {
			releaseAudioHoldInternal(r.discard());
		} else if (e instanceof HangupRequested h) {
			handleHangupRequested(h.closingMessage(), h.queued());
		} else if (e instanceof TransferRequested t) {
			handleTransferRequested(t);
		} else if (e instanceof Resumed r) {
			handleResumed(r.modelSession(), r.outcome());
		} else if (e instanceof ModelReconnected) {
			handleModelReconnected();
		}
	}

	// 对外生命周期入口

	/** 一个逻辑会话只允许一个 Runner，拒绝重复运行而不清理既有所有者。 */
	void claimRunner() {
		if (!runnerClaimed.compareAndSet(false, true)) {
			throw new IllegalStateException("会话已由其他 Runner 驱动");
		}
	}

	/** 绑定模型会话（连接建立前调用，运行在 AGI 线程） */
	public synchronized void bindModelSession(RealtimeModelSession modelSession) {
		if (isOver()) {
			modelSession.close();
			throw new IllegalStateException("会话已结束");
		}
		this.modelSession = modelSession;
		this.turnContext.setSpeaker(this);
		this.turnContext.setCallControl(this);
		this.turnContext.setDigitReceiver(this);
	}

	/** Runner 登记会话和准备媒体后调用，connect 回调在绑定前不能进入控制循环。 */
	public void openModel() throws Exception {
		openModel(null, false);
	}

	private void openModel(TransferOutcome outcome, boolean reconnecting) throws Exception {
		Integer inputRate = adapter.getInputSampleRate(config);
		int rate = inputRate == null ? RealtimeSessionConfig.DEFAULT_SAMPLE_RATE : inputRate;
		if (rate <= 0 || rate > 192000) {
			throw new IllegalArgumentException("模型输入采样率非法");
		}
		inputResampler = rate == RealtimeSessionConfig.DEFAULT_SAMPLE_RATE ? null
				: new com.qidiangk.smart.voice.asterisk.media.PcmResampler(RealtimeSessionConfig.DEFAULT_SAMPLE_RATE,
						rate);
		long currentGeneration = ++generation;
		// 把新代次注入配置（同 AGI 线程、createSession 之前），供按代次重建会话的 provider（customize）消费：
		// fresh(gen==1) 走建房+hello，resume(gen>1) 走房间健康复用/重派/重建+cmd.resume(nextGeneration==gen)。
		config.setGeneration((int) currentGeneration);
		PreparedModelListener listener = new PreparedModelListener(e -> post(currentGeneration, e));
		RealtimeModelSession created = null;
		SpeakerGate preparedGate = null;
		try {
			created = adapter.createSession(config, listener);
			if (config.getExecutionMode() == ExecutionMode.JAVA_REALTIME) {
				var resampler = inputResampler;
				RealtimeModelSession session = created;
				GatedRealtimeModel transport = session instanceof GatedRealtimeModel gated ? gated : null;
				GatedRealtimeModel coordinated = transport != null && transport.supportsSpeakerGate() ? transport
						: null;
				java.util.function.BooleanSupplier gatePlaying = () -> responseGenerating
						|| pipeline.isBotAudioPlaying()
						|| (coordinated == null
								&& (systemSpeechArmed || (transport == null && speakerResponsePending)));
				// 防旁人打断：VoxLock 目标说话人提取置于门控上游（模型无关，全模型族覆盖）
				VoxLockExtractor extractor = new VoxLockExtractor(speakerModels, gatePlaying);
				preparedGate = SpeakerGate.open(speakerModels, config, session, coordinated != null,
						gatePlaying,
						token -> interruptVerifiedSpeaker(session, coordinated, currentGeneration, token),
						pcm -> resampler == null ? pcm : resampler.process(pcm, 0, pcm.length),
						pipeline::archiveUserAudio,
						reason -> submitOwner(() -> handleGateFailure(session, currentGeneration, reason)));
				if (preparedGate != null) {
					voxLockExtractor = extractor;
				} else {
					extractor.close();
				}
				if (transport != null) {
					transport.setSpeakerGateEnabled(preparedGate != null && preparedGate.effective());
				}
			}
			synchronized (this) {
				if (isOver()) {
					throw new IllegalStateException("会话已结束");
				}
				bindModelSession(java.util.Objects.requireNonNull(created, "模型适配器返回空会话"));
				speakerGate = preparedGate;
				modelListener = listener;
			}
			SessionEvent readyEvent = null;
			if (reconnecting) {
				connectReplacement(created);
				if (created.isClosed()) {
					throw new IllegalStateException("新模型连接已关闭");
				}
				readyEvent = new ModelReconnected();
			} else {
				created.connect();
				if (outcome != null) {
					readyEvent = new Resumed(created, outcome);
				}
			}
			if (isOver() || support.isHangup()) {
				throw new IllegalStateException("建连期间通话已结束");
			}
			gatedModelInputReady = true;
			listener.activate(readyEvent);
		} catch (Exception failure) {
			if (preparedGate != null) {
				preparedGate.close();
			}
			if (voxLockExtractor != null) {
				voxLockExtractor.close();
				voxLockExtractor = null;
			}
			speakerGate = null;
			gatedModelInputReady = false;
			listener.close();
			synchronized (this) {
				if (modelSession == created) {
					modelSession = null;
					modelListener = null;
				}
			}
			if (created != null) {
				try {
					created.close();
				} catch (Exception closeFailure) {
					failure.addSuppressed(closeFailure);
				}
			}
			throw failure;
		}
	}

	private void connectReplacement(RealtimeModelSession session) throws Exception {
		var connecting = LIFECYCLE_TASKS.submit(() -> {
			session.connect();
			return null;
		});
		try {
			connecting.get(MODEL_RECONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS);
		} finally {
			if (!connecting.isDone()) {
				connecting.cancel(true);
			}
		}
	}

	/**
	 * 会话建立完成：触发拦截器 onSessionStart、启动巡检心跳，并延迟一拍仲裁开场。
	 */
	public void fireSessionStart() {
		if (isOver() || !started.compareAndSet(false, true)) {
			return;
		}
		post(new SessionStart());
		long greetingGeneration = generation;
		greetingTask = DELAY_SCHEDULER.schedule(() -> post(greetingGeneration, new GreetingCheck()),
				GREETING_ARBITRATION_MS, TimeUnit.MILLISECONDS);
	}

	/**
	 * 通道用户音频回调（8kHz 16位单声道 PCM）。支持本地门控的会话在独立线程按帧处理与发送。
	 */
	public void onUserAudio(byte[] pcm) {
		SessionPhase current = phase.get();
		if (current == SessionPhase.TERMINATED || current == SessionPhase.RECONNECTING) {
			return;
		}
		// 单次快照读，避免多次读 volatile modelSession 途中被置 null 导致 NPE
		RealtimeModelSession session = modelSession;
		if (current == SessionPhase.CONVERSING && phase.get() == current && Fc.notNull(session)
				&& !session.isClosed()) {
			// 收号期间（含收音语播报）用户语音不上送模型：服务端 VAD/本地门控均看不到开口，
			// 不会触发打断或自动应答；仅留档。收号只认按键与超时。
			if (digitCollecting) {
				if (!collectAudioDropLogged) {
					collectAudioDropLogged = true;
					log.info("[Realtime] 收号期间用户语音不上送模型（仅留档）, channel={}", channelName);
				}
				pipeline.archiveUserAudio(pcm);
				return;
			}
			SpeakerGate gate = speakerGate;
			if (gate != null) {
				if (gatedModelInputReady) {
					VoxLockExtractor extractor = voxLockExtractor;
					gate.offer(extractor != null ? extractor.process(pcm) : pcm);
				}
				return;
			}
			var resampler = inputResampler;
			if (resampler == null) {
				session.appendAudio(pcm);
			} else {
				synchronized (resampler) {
					session.appendAudio(resampler.process(pcm, 0, pcm.length));
				}
			}
		}
		pipeline.archiveUserAudio(pcm);
	}

	private CompletableFuture<Boolean> interruptVerifiedSpeaker(RealtimeModelSession model,
			GatedRealtimeModel coordinated,
			long gateGeneration, long token) {
		var result = new CompletableFuture<Boolean>();
		submitOwner(() -> {
			if (generation != gateGeneration || model != modelSession || phase.get() != SessionPhase.CONVERSING) {
				result.complete(false);
				return;
			}
			if (coordinated == null && result.isDone()) {
				return;
			}
			boolean pending = model instanceof GatedRealtimeModel transport
					? transport.hasPendingGeneration()
					: speakerResponsePending;
			boolean active = responseGenerating || pipeline.isBotAudioPlaying() || pending
					|| (coordinated == null && systemSpeechArmed);
			if (active && (coordinated == null || token == coordinated.responseToken())) {
				revokeScope();
				discardPreviousTurnPlayback();
				interrupted = true;
				turnContext.setInterrupted(true);
				pipeline.interrupt();
			}
			if (coordinated == null) {
				// 同一会话先发送取消，再由门控线程补送已确认的音频。
				if (active) {
					try {
						model.cancelResponse();
					} catch (RuntimeException failure) {
						log.warn("[Realtime] 模型取消未发送，继续补送已确认的主叫音频, channel={}", channelName, failure);
					}
				}
				result.complete(true);
				return;
			}
			coordinated.cancelForSpeakerGate(token).whenComplete((accepted, failure) -> {
				if (failure == null) {
					result.complete(accepted);
				} else {
					result.completeExceptionally(failure);
				}
			});
		});
		return result.completeOnTimeout(false, 500, TimeUnit.MILLISECONDS);
	}

	private void handleGateFailure(RealtimeModelSession model, long gateGeneration, String reason) {
		if (generation != gateGeneration || model != modelSession || phase.get() == SessionPhase.RECONNECTING) {
			return;
		}
		log.error("[Realtime] Speaker gate transport failed, sessionId={}, reason={}", sessionId, reason);
		SpeakerGate gate = speakerGate;
		if (gate != null) {
			gate.close();
		}
		if (model instanceof GatedRealtimeModel transport) {
			transport.abortTransport();
		}
		if (!requestModelReconnect(reason)) {
			handleTermination("speaker_gate", reason);
		}
	}

	/**
	 * 会话结束清理（运行在 AGI 线程）：置终态 → 停心跳 → 关控制线程 → 停播放 → 关模型 → onSessionEnd
	 */
	public void shutdown() {
		if (!shutdown.compareAndSet(false, true)) {
			return;
		}
		stopCachedPlayback("SHUTDOWN");
		queuedManagedTransfers.forEach(f -> f.completeExceptionally(new IllegalStateException("会话已关闭")));
		ManagedTransfer pending = managedTransfer.getAndSet(null);
		if (pending != null) {
			pending.result().completeExceptionally(new IllegalStateException("转接完成前会话已关闭"));
		}
		phase.set(SessionPhase.TERMINATED);
		revokeScope();
		if (greetingTask != null) {
			greetingTask.cancel(false);
		}
		stopTicker();
		control.shutdownNow();
		try {
			pipeline.close();
		} finally {
			try {
				closeModel();
			} finally {
				invokeEndHooks();
			}
		}
	}

	/** 终结快照无电话句柄，媒体释放后独立执行；超时取消不冒称业务网络请求已撤回。 */
	private void invokeEndHooks() {
		try {
			TurnContext snapshot = turnContext.detachedCopy();
			var task = new java.util.concurrent.FutureTask<Void>(() -> {
				forEachInterceptor(i -> i.onSessionEnd(snapshot));
				return null;
			});
			TurnScope terminal = new TurnScope(new TurnScope.Snapshot(sessionId, generation, config.getSnapshotId(),
					snapshot.getUtteranceId(), snapshot.getTurnSeq().get(), snapshot.getUserText(),
					snapshot.getBotText()),
					Duration.ofSeconds(5), () -> true, Runnable::run);
			snapshot.setScope(terminal);
			terminal.register(task);
			DELAY_SCHEDULER.schedule(terminal::close, 5, TimeUnit.SECONDS);
			try {
				LIFECYCLE_TASKS.execute(task);
			} catch (RejectedExecutionException rejected) {
				terminal.close();
				throw rejected;
			}
		} catch (RuntimeException failure) {
			log.error("[Realtime] 终结钩子未能调度, sessionId={}, error={}", sessionId, failure.getClass().getSimpleName());
		}
	}

	/** 会话是否已结束（供调度器收尾日志用） */
	public boolean isOver() {
		return phase.get() == SessionPhase.TERMINATED;
	}

	/**
	 * 会话是否处于正常 AI 对话阶段（{@link SessionPhase#CONVERSING}）——管理端人工介入（直呼转接）仅在此阶段被受理，
	 * 与 {@link #transferToDial} 内部守卫同源。业务侧据此按 FSM 识别 AI 桥接状态，替代脆弱的 {@code linkedChannel}／通道名
	 * 子串匹配：多实例／customize 下主叫在 AI 阶段即与媒体腿桥接，{@code linkedChannel} 非空并不代表已转人工。
	 */
	public boolean isConversing() {
		return phase.get() == SessionPhase.CONVERSING;
	}

	public String getTenant() {
		return config.getTenant();
	}

	public String getAgentId() {
		return config.getAgentId();
	}

	public String getChannelUniqueId() {
		String id = support.getUniqueId();
		return id == null || id.isBlank() ? channelName : id;
	}

	/** 管理命令完成于 AGI 所有者线程的实际挂机收尾，不能把入队当完成。 */
	public java.util.concurrent.CompletionStage<Void> requestManagedHangup() {
		forceHangup();
		return termination.minimalCompletionStage();
	}

	/** 只接受一个在途管理转接；校验和状态变更都在会话控制线程中执行。 */
	public java.util.concurrent.CompletionStage<TransferOutcome> requestManagedTransfer(String dial, boolean resume) {
		if (dial == null || dial.isBlank()) {
			return java.util.concurrent.CompletableFuture.failedStage(new IllegalArgumentException("转接目标不能为空"));
		}
		return requestManagedTransfer(TransferRequest.toDial(dial, 0, resume));
	}

	/** 标准队列与直呼使用同一状态机和真实执行结果。 */
	public java.util.concurrent.CompletionStage<TransferOutcome> requestManagedTransfer(TransferRequest request) {
		java.util.Objects.requireNonNull(request, "缺少转接请求");
		var result = new java.util.concurrent.CompletableFuture<TransferOutcome>();
		queuedManagedTransfers.add(result);
		result.whenComplete((r, e) -> queuedManagedTransfers.remove(result));
		try {
			control.execute(() -> {
				if (!isConversing() || !managedTransfer.compareAndSet(null, new ManagedTransfer(request, result))) {
					result.completeExceptionally(new IllegalStateException("会话不在AI对话状态或已有转接在途"));
					return;
				}
				try {
					executeTransferSequence(request, null, false);
				} catch (RuntimeException e) {
					managedTransfer.set(null);
					result.completeExceptionally(e);
				}
			});
		} catch (java.util.concurrent.RejectedExecutionException e) {
			result.completeExceptionally(e);
		}
		return result.minimalCompletionStage();
	}

	/** 转接执行器返回后由 Runner 报告；只结束对应的管理命令。 */
	public void completeManagedTransfer(TransferRequest request, TransferOutcome outcome) {
		ManagedTransfer pending = managedTransfer.get();
		if (pending != null && pending.request() == request && managedTransfer.compareAndSet(pending, null)) {
			pending.result().complete(outcome);
		}
	}

	/**
	 * 请求立即挂机：<b>可从任意线程调用</b>。
	 */
	public void forceHangup() {
		if (phase.getAndSet(SessionPhase.TERMINATED) == SessionPhase.TERMINATED) {
			return;
		}
		stopCachedPlayback("HANGUP");
		revokeScope();
		log.info("[Realtime] 请求立即挂机, channel={}", channelName);
		hangupNow();
	}

	/**
	 * 阻塞取出一个会话生命周期信号（AGI 主线程消费）
	 */
	public SessionSignal takeSignal(long timeout, TimeUnit unit) throws InterruptedException {
		return signals.poll(timeout, unit);
	}

	/** 用户最后一句话 */
	public String getLastUserText() {
		return lastUserText;
	}

	/** 取出并清空待执行的转人工请求（仅 AGI 主线程调用） */
	public TransferRequest takeTransferRequest() {
		return transferRequest.getAndSet(null);
	}

	/** 诊断统计：写入失败丢弃块数 */
	public long getDroppedFrames() {
		return pipeline.getDroppedFrames();
	}

	/** 诊断统计：写入失败丢弃字节数 */
	public long getDroppedBytes() {
		return pipeline.getDroppedBytes();
	}

	// RealtimeSessionListener（全部只投递，不就地处理）

	@Override
	public void onUserSpeechStarted() {
		post(new UserSpeechStarted());
	}

	@Override
	public void onUserSpeechStopped() {
		post(new UserSpeechStopped());
	}

	@Override
	public void onUserTranscript(String transcript) {
		post(new UserTranscript(transcript));
	}

	@Override
	public void onUserFinal(String reqId, String utteranceId, String transcript) {
		post(new UserFinal(reqId, utteranceId, transcript));
	}

	@Override
	public void onResponseCreated() {
		post(new ResponseCreated(null, null, null, false));
	}

	@Override
	public void onResponseCreated(String reqId, String responseId, String utteranceId, boolean system) {
		post(new ResponseCreated(reqId, responseId, utteranceId, system));
	}

	@Override
	public void onSessionConfigured(Integer serverOutputSampleRate) {
		post(new SessionConfigured(serverOutputSampleRate));
	}

	@Override
	public void onBotAudio(byte[] pcm) {
		post(new BotAudio(pcm));
	}

	@Override
	public void onBotAudioDone() {
		onBotAudioDone(null);
	}

	@Override
	public void onBotAudioDone(String responseId) {
		post(new BotAudioDone(responseId));
	}

	@Override
	public void onBotTranscriptDelta(String partialTranscript) {
		// 薄扩展入口：原生会话不消费该事件，由插件监听器先处理，再按原接口契约保持可选。
	}

	@Override
	public void onBotTranscript(String transcript) {
		onBotTranscript(null, transcript);
	}

	@Override
	public void onBotTranscript(String responseId, String transcript) {
		post(new BotTranscript(responseId, transcript));
	}

	@Override
	public void onResponseDone(boolean truncated) {
		onResponseDone(null, truncated);
	}

	@Override
	public void onResponseDone(String responseId, boolean truncated) {
		post(new ResponseDone(responseId, truncated));
	}

	@Override
	public void onFunctionCall(FunctionCallRequest request) {
		if (request == null) {
			forceHangup();
			return;
		}
		post(new FunctionCall(new FunctionCallRequest().setCallId(request.getCallId())
				.setName(request.getName()).setArguments(request.getArguments())));
	}

	@Override
	public void onError(String message) {
		post(new ModelError(message));
	}

	@Override
	public void onReconnectRequired(String reason) {
		post(new ModelError(reason, true));
	}

	@Override
	public void onClosed(int code, String reason) {
		post(new ModelClosed(code, reason));
	}

	// RealtimeSpeaker / RealtimeCallControl（只投递）

	@Override
	public void speak(String text) {
		post(new SkillSpeak(text));
	}

	@Override
	public void instruct(String instruction, String fallbackText) {
		post(new SkillInstruct(instruction, fallbackText));
	}

	@Override
	public void requestAudioHold(long timeoutMs) {
		post(new AudioHoldRequested(timeoutMs));
	}

	@Override
	public void prearmAudioHold(long timeoutMs) {
		post(new AudioHoldRequested(timeoutMs, true));
	}

	/** 插件安全门控释放入口：只投递，由本会话控制线程完成实际释放，避免跨线程修改音频状态。 */
	@Override
	public void releaseAudioHold(boolean discard) {
		post(new SessionEvent.AudioHoldReleased(discard));
	}

	@Override
	public void speakQueued(String text) {
		post(new SkillSpeakQueued(text));
	}

	@Override
	public void instructQueued(String instruction, String fallbackText) {
		post(new SkillInstructQueued(instruction, fallbackText));
	}

	/** 缓存音频播报（系统替换）：复制 PCM 后只投递，由控制线程按采样率守卫决定独立播放或退化朗读。 */
	@Override
	public void speakCachedPcm(byte[] pcm24kMono16, String text, String label) {
		post(new SessionEvent.SkillSpeakCachedPcm(pcm24kMono16 == null ? null : pcm24kMono16.clone(), text, label));
	}

	/** 缓冲音频播报（保留候选）：复制 PCM 后只投递，由控制线程按采样率守卫决定独立播放或退化朗读。 */
	@Override
	public void speakBufferPcm(byte[] pcm24kMono16, String text, String label) {
		post(new SessionEvent.SkillSpeakBufferPcm(pcm24kMono16 == null ? null : pcm24kMono16.clone(), text, label));
	}

	@Override
	public void hangup(String closingMessage) {
		post(new HangupRequested(closingMessage, false));
	}

	@Override
	public void hangupQueued(String closingMessage) {
		post(new HangupRequested(closingMessage, true));
	}

	@Override
	public void transfer(String queueName, int ringTime, String announceContent, boolean announceByInstruction) {
		post(new TransferRequested(new TransferRequest(queueName, ringTime), announceContent, announceByInstruction,
				false));
	}

	@Override
	public void transferQueued(String queueName, int ringTime, String announceContent, boolean announceByInstruction) {
		post(new TransferRequested(new TransferRequest(queueName, ringTime), announceContent, announceByInstruction,
				true));
	}

	/**
	 * 直呼指定坐席转人工（不经队列）：让出通道交由 {@code Dial({dialString})} 直接桥接主叫与坐席。
	 * 复用“控制线程投递 → AGI 主线程 EXEC”链路（AGI 命令通道互斥，禁止跨线程直接 EXEC），仅投递即返回，
	 * 实际拨号在 AGI 主线程执行；会话非 {@link SessionPhase#CONVERSING} 阶段调用将被忽略。
	 *
	 * @param dialString  完整拨号串（含 {@code PJSIP/} 前缀，由调用方渲染：分机={@code PJSIP/{ext}}，手机={@code PJSIP/{号码}@{线路}}）
	 * @param resumeAfter 转接结束后是否回切 AI 客服继续服务
	 */
	public void transferToDial(String dialString, boolean resumeAfter) {
		post(new TransferRequested(TransferRequest.toDial(dialString, 0, resumeAfter), null, false, false));
	}

	// 收号（DTMF）

	/** DTMF 按键到达（端对端经媒体管线、customize 经控制协议上行）：仅收号期间入队 */
	@Override
	public void onDtmf(char digit) {
		if (!digitCollecting) {
			return;
		}
		digitQueue.offer(digit);
		receiveLastKeyAt = System.currentTimeMillis();
		String endKey = receiveEndKey;
		if (Fc.isNotBlank(endKey) && endKey.equals(String.valueOf(digit))) {
			receiveEndHit = true;
			// 命中结束键：立即停止收音语播报与在途模型响应（控制线程执行）
			submitOwner(() -> {
				stopCachedPlayback("DTMF_END_KEY");
				pipeline.interrupt();
				suppressModelResponse();
			});
		}
	}

	/**
	 * 阻塞收号：播报期间按键即缓存；命中结束键立即停播并返回（数字结束键本身计入结果，# 仅作终止符）；
	 * 未命中结束键则持续累积按键，超时按“播报结束后无任何按键操作的空闲时长”计，每次按键归零；
	 * 收号期间用户说话不打断（见 handleUserSpeechStarted/handleUserTranscript 的收号保护）。
	 * 运行在业务虚拟线程，按节拍轮询以便及时感知终结。
	 */
	@Override
	public String receive(String endKey, long timeoutMs) {
		long utterance = turnContext.getUtteranceId();
		log.info("[Realtime] 收号开始, endKey={}, timeoutMs={}, utterance={}, channel={}", endKey, timeoutMs, utterance, channelName);
		collectAudioDropLogged = false;
		digitQueue.clear();
		receiveEndKey = endKey;
		receiveEndHit = false;
		receiveLastKeyAt = 0;
		digitCollecting = true;
		RealtimeModelSession collectingSession = modelSession;
		if (Fc.notNull(collectingSession)) {
			collectingSession.setDigitCollecting(true);
		}
		try {
			// 超时从播报结束后起算：先等播报启动（模型响应落地延迟给 2s 武装宽限），再等播报落地
			long armDeadline = System.currentTimeMillis() + 2000;
			while (!isOver() && !receiveEndHit && turnContext.getUtteranceId() == utterance
					&& !responseGenerating && !pipeline.isBotAudioPlaying()
					&& System.currentTimeMillis() < armDeadline) {
				Thread.sleep(50);
			}
			// response.done 与首帧音频之间存在空窗，须连续静默 600ms 才认定播报结束
			long idleSince = 0;
			while (!isOver() && !receiveEndHit && turnContext.getUtteranceId() == utterance) {
				if (responseGenerating || pipeline.isBotAudioPlaying()) {
					idleSince = 0;
				} else if (idleSince == 0) {
					idleSince = System.currentTimeMillis();
				} else if (System.currentTimeMillis() - idleSince >= 600) {
					break;
				}
				Thread.sleep(100);
			}
			long idleBase = System.currentTimeMillis();
			StringBuilder sb = new StringBuilder();
			// 结束键可能在播报等待环期间命中：主循环须先排空已缓存按键再退出，否则丢按键
			while (!isOver() && turnContext.getUtteranceId() == utterance) {
				long last = receiveLastKeyAt > 0 ? receiveLastKeyAt : idleBase;
				long remaining = timeoutMs > 0 ? last + timeoutMs - System.currentTimeMillis() : Long.MAX_VALUE;
				if (remaining <= 0) {
					break;
				}
				Character digit = digitQueue.poll(receiveEndHit ? 50L : Math.min(remaining, 500L),
						TimeUnit.MILLISECONDS);
				if (digit == null) {
					if (receiveEndHit) {
						break;
					}
					continue;
				}
				if (Fc.isNotBlank(endKey) && endKey.equals(String.valueOf(digit))) {
					// 结束键为 # 时仅作终止符；数字结束键（菜单场景）本身即收号结果
					if (!"#".equals(endKey)) {
						sb.append(digit);
					}
					break;
				}
				sb.append(digit);
			}
			return sb.isEmpty() ? null : sb.toString();
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return null;
		} finally {
			log.info("[Realtime] 收号结束, utteranceChanged={}, endHit={}, channel={}",
					turnContext.getUtteranceId() != utterance, receiveEndHit, channelName);
			digitCollecting = false;
			RealtimeModelSession doneSession = modelSession;
			if (Fc.notNull(doneSession)) {
				doneSession.setDigitCollecting(false);
			}
			digitQueue.clear();
			receiveEndKey = null;
			receiveEndHit = false;
			receiveLastKeyAt = 0;
		}
	}

	// 控制线程：轮次事件处理

	private void handleUserSpeechStarted(long audioStartMs) {
		// 收号期间用户说话不打断：仅刷新活动并压制模型自动应答，收号继续等待按键
		if (digitCollecting) {
			lastActivityAt = System.currentTimeMillis();
			suppressModelResponse();
			return;
		}
		userSpokeFirst = true;
		userSpeaking = true;
		lastActivityAt = System.currentTimeMillis();
		// 新用户发言：缓存播放立即停止且旧 done 失效（与候选打断同源，不受执行模式影响）
		stopCachedPlayback("USER_SPEECH_STARTED");
		SpeakerGate gate = speakerGate;
		if (config.getExecutionMode() == ExecutionMode.PYTHON_AGENT || (gate != null && gate.effective())) {
			// 开口通知只更新活动状态，停播由本通门控确认。
			if (gate != null && gate.isDirectAt(audioStartMs)
					&& !responseGenerating && !pipeline.isBotAudioPlaying()) {
				revokeScope();
				discardPreviousTurnPlayback();
			}
			return;
		}
		revokeScope();
		discardPreviousTurnPlayback();
		// Barge-in 判定：responseGenerating（已创建未落地）或 isBotAudioPlaying（真实音频在播）。
		// 须用 isBotAudioPlaying 而非 isPlaying——后者因持续补静音帧恒为 true，会把轮次间正常开口误判为打断。
		if (responseGenerating || pipeline.isBotAudioPlaying()) {
			log.info("[Realtime] 检测到用户打断, 停止模型播放, channel={}", channelName);
			interrupted = true;
			turnContext.setInterrupted(true);
			pipeline.interrupt();
			cancelModelResponse();
		}
	}

	private void discardPreviousTurnPlayback() {
		pendingIntercept = false;
		if (audioHoldUntil > 0) {
			releaseAudioHoldInternal(true);
		}
		pendingQueuedSpeak = null;
	}

	/**
	 * customize 最终发言：记录 reqId／utteranceId 关联标识（供 turn.decision 回显）后，复用统一转写处理与拦截链。
	 * 端对端厂商走 {@link #handleUserTranscript}（无关联标识），二者共享同一条拦截链与裁决逻辑。
	 */
	private void handleUserFinal(String reqId, String utteranceId, String text) {
		if (phase.get() != SessionPhase.CONVERSING) {
			emitTurnDecision(reqId, utteranceId, "claimed");
			return;
		}
		if (audioHoldPrearm && audioHoldUntil > System.currentTimeMillis()) {
			pendingIntercept = false;
			pendingQueuedSpeak = null;
		} else {
			discardPreviousTurnPlayback();
		}
		turnReqId = reqId;
		turnUtteranceId = utteranceId;
		turnClaimed = false;
		handleUserTranscript(text);
	}

	private void handleUserTranscript(String transcript) {
		if (phase.get() != SessionPhase.CONVERSING) {
			return;
		}
		// 收号期间用户说话不进入新轮次：抑制模型应答并回显 claimed，收号继续
		if (digitCollecting) {
			emitTurnDecision(turnReqId, turnUtteranceId, "claimed");
			return;
		}
		// 新转写：缓存播放立即停止且旧 done 失效
		stopCachedPlayback("USER_TRANSCRIPT");
		lastUserText = transcript;
		turnContext.setUserText(transcript);
		turnContext.setUtteranceId(turnContext.getUtteranceId() + 1);
		newScope();
		decisionDeadlineNanos = 0;
		idleCount = 0;
		lastActivityAt = System.currentTimeMillis();
		// 取出与本句转写对应的用户音频留档（内存 PCM）
		byte[] userPcm = pipeline.drainUserAudio();
		record(Role.USER, userPcm, transcript, 8000, false, pipeline.isUserArchiveIncomplete());
		turnContext.appendDialogue("用户", transcript);
		continueInterceptors(0);
	}

	/** 异步规则独占当前位置，完成后才继续下一条；所有 MODEL 规则共享预算。 */
	private void continueInterceptors(int from) {
		TurnScope scope = turnContext.getScope();
		if (scope == null || !scope.isValid()) {
			return;
		}
		// 捕获本轮 customize 关联标识（端对端厂商为 null）：异步租约回调稍后触发，须用发起时的标识回显 turn.decision
		final String reqId = turnReqId;
		final String utteranceId = turnUtteranceId;
		for (int index = from; index < interceptors.size(); index++) {
			RealtimeTurnInterceptor interceptor = interceptors.get(index);
			try {
				if (interceptor.usesAsyncDecision()) {
					if (decisionDeadlineNanos == 0) {
						decisionDeadlineNanos = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(2000);
					}
					if (System.nanoTime() - decisionDeadlineNanos >= 0) {
						continue;
					}
					int next = index + 1;
					// 异步判定开始：通知 customize 侧继续等待（holding），同一 reqId 重登记；端对端厂商 no-op
					emitTurnDecision(reqId, utteranceId, "holding");
					TurnDecisionLease lease = new TurnDecisionLease(scope, decisionDeadlineNanos, DELAY_SCHEDULER,
							(claimed, action) -> {
								decisionLease = null;
								if (claimed) {
									emitTurnDecision(reqId, utteranceId, "claimed");
									claimUserTextIntercept(interceptor);
								}
								try {
									if (action != null) {
										action.run();
									}
								} finally {
									if (!claimed) {
										continueInterceptors(next);
									}
									if (decisionLease == null && audioHoldUntil <= System.currentTimeMillis()) {
										releaseAudioHoldInternal(claimed);
									}
								}
							});
					decisionLease = lease;
					try {
						interceptor.decideUserText(turnContext, lease);
					} catch (Exception failure) {
						lease.pass();
					}
					return;
				}
				if (interceptor.interceptUserText(turnContext)) {
					emitTurnDecision(reqId, utteranceId, "claimed");
					claimUserTextIntercept(interceptor);
					return;
				}
			} catch (Exception e) {
				log.warn("[Realtime] 用户转写拦截失败, interceptor={}, error={}",
						interceptor.getClass().getSimpleName(), e.getClass().getSimpleName());
			}
		}
		// 拦截链全部放行：通知 customize 侧可据最终文本/上下文/tools 生成（pass）；端对端厂商 no-op
		emitTurnDecision(reqId, utteranceId, "pass");
	}

	private synchronized void newScope() {
		revokeScope();
		if (phase.get() != SessionPhase.CONVERSING) {
			return;
		}
		long version = generation;
		long utterance = turnContext.getUtteranceId();
		TurnScope scope = new TurnScope(new TurnScope.Snapshot(sessionId, version, config.getSnapshotId(),
				utterance, turnContext.getTurnSeq().get(), turnContext.getUserText(), turnContext.getBotText()),
				Duration.ofSeconds(60),
				() -> phase.get() == SessionPhase.CONVERSING && generation == version
						&& turnContext.getUtteranceId() == utterance,
				this::submitOwner);
		turnContext.setScope(scope);
		scope.register(DELAY_SCHEDULER.schedule(scope::close, 60, TimeUnit.SECONDS));
	}

	private synchronized void revokeScope() {
		TurnScope scope = turnContext.getScope();
		turnContext.setScope(null);
		if (scope != null) {
			scope.close();
		}
		TurnDecisionLease lease = decisionLease;
		decisionLease = null;
		if (lease != null) {
			lease.close();
		}
	}

	private void submitOwner(Runnable action) {
		try {
			control.execute(() -> {
				if (isOver()) {
					return;
				}
				try {
					action.run();
				} catch (Exception failure) {
					log.warn("[Realtime] 异步提交失败, error={}", failure.getClass().getSimpleName());
				}
			});
		} catch (RejectedExecutionException rejected) {
			forceHangup();
			throw rejected;
		}
	}

	private void claimUserTextIntercept(RealtimeTurnInterceptor interceptor) {
		revokeScope();
		releaseAudioHoldInternal(true);
		stopCachedPlayback("INTERCEPT_CLAIMED");
		log.info("[Realtime] 拦截器[{}]认领关键字拦截, 取消模型本轮自动应答, channel={}",
				interceptor.getClass().getSimpleName(), channelName);
		interrupted = true;
		turnContext.setInterrupted(true);
		pipeline.interrupt();
		if (turnReqId != null) {
			// 已通过 turn.decision 通知 worker 放弃自动应答。若已准入的旧播报仍在途，按该响应取消。
			turnClaimed = true;
			if (responseGenerating) {
				cancelModelResponse();
			}
			return;
		}
		if (responseGenerating) {
			cancelModelResponse();
			return;
		}
		// 响应尚未生成（转写早于 response.created）：置位，响应到达即取消
		pendingIntercept = true;
	}

	private void handleResponseCreated(String reqId, String responseId, String utteranceId, boolean system) {
		if (responseId != null && !system && (turnClaimed || digitCollecting || !java.util.Objects.equals(reqId, turnReqId)
				|| phase.get() != SessionPhase.CONVERSING)) {
			emitResponseAccepted(reqId, responseId, false, turnContext.getTurnSeq().get(), "discard", "intercepted");
			return;
		}
		speakerResponsePending = false;
		responseSeq++;
		receivedBytes = 0;
		playedSnapshot = pipeline.getPlayedBytes();
		droppedSnapshot = pipeline.getDroppedBytes();
		responseGenerating = true;
		lastActivityAt = System.currentTimeMillis();
		// 记录 customize 关联标识（端对端厂商为 null）：供 response.accepted 与播放门控释放/丢弃回显
		currentResponseId = responseId;
		if (utteranceId != null) {
			turnUtteranceId = utteranceId;
		}
		turnContext.beginTurn();
		// owner 在此分配 turnSeq（beginTurn 已递增），用于 response.accepted 回显
		long turnSeq = turnContext.getTurnSeq().get();
		if (pendingIntercept && !system) {
			// 关键字拦截待取消：本轮已被拦截器接管，取消自动应答且不触发 beforeTurn。
			// 本轮不消费 systemSpeechArmed：它即将被取消、不会发声，而标记指向的技能播报可能因服务端响应在途
			// 被协议层暂缓（其 response.create 要等本轮 response.done 后才冲刷下发），须留给真正播报的那轮，
			// 否则播报轮会被误判为对话轮次而触发 beforeTurn/afterTurn
			pendingIntercept = false;
			turnContext.setInterrupted(true);
			interrupted = true;
			currentResponseSystemDriven = false;
			// customize：本轮已被接管，拒绝准入并丢弃（!accepted 必为 discard）；端对端厂商 no-op
			emitResponseAccepted(reqId, responseId, false, turnSeq, "discard", "intercepted");
			cancelModelResponse();
			log.info("[Realtime] 关键字拦截: 已取消模型本轮自动应答, channel={}", channelName);
			return;
		}
		if (system) {
			pendingIntercept = false;
		}
		// 消费系统播报标记：判定本轮是否为 speakText/speakInstruction 注入的系统播报（非真实对话轮次）。
		// customize 的开场语/技能播报由 response.created 的 system 标记声明（startConversation 不置 systemSpeechArmed）。
		currentResponseSystemDriven = responseId != null ? system : systemSpeechArmed || system;
		systemSpeechArmed = false;
		// 新一轮响应开始，复位打断状态
		interrupted = false;
		// 系统播报轮次无用户输入，跳过 beforeTurn（前置技能注入对固定/指令播报无意义且可能干扰）
		if (!currentResponseSystemDriven) {
			forEachInterceptor(i -> i.beforeTurn(turnContext));
		}
		// customize 响应准入：KB 自动检索播放保持活跃则 gate=hold（Python 暂缓发声，待 cmd.playback_gate 释放），
		// 否则 release；owner 执行完一次 beforeTurn 后回显 response.accepted。端对端厂商 no-op（responseId 为 null）。
		String gate = !currentResponseSystemDriven && audioHoldUntil > System.currentTimeMillis() ? "hold" : "release";
		emitResponseAccepted(reqId, responseId, true, turnSeq, gate, null);
		log.debug("[Realtime] 模型新一轮响应开始, 打断状态已复位, seq={}, 系统播报={}", responseSeq, currentResponseSystemDriven);
	}

	private boolean matchesResponse(String responseId) {
		return responseId == null || responseId.equals(currentResponseId);
	}

	private void handleBotAudio(byte[] pcm) {
		// 留档始终累积（含被打断前已生成的部分）
		pipeline.archiveBotAudio(pcm);
		receivedBytes += pcm.length;
		if (interrupted) {
			return;
		}
		checkAudioHoldExpiry();
		// 音频保持期间：缓冲不投喂，等待 MODEL 规则异步判定结果（命中则丢弃，超时则释放）
		if (decisionLease != null || audioHoldUntil > System.currentTimeMillis()) {
			if (pcm.length > 1_048_576 - audioHoldBuffer.size()) {
				forceHangup();
				return;
			}
			audioHoldBuffer.write(pcm, 0, pcm.length);
			return;
		}
		// 入匀速投喂队列，按 20ms 节拍写入播放器
		pipeline.feedBotAudio(pcm);
	}

	private void handleBotAudioDone() {
		byte[] data = pipeline.drainBotAudio();
		if (data.length == 0) {
			return;
		}
		turnContext.setBotAudio(data);
		botAudio = data;
	}

	private void handleResponseDone(boolean truncated) {
		boolean finishedSystemSpeech = currentResponseSystemDriven;
		speakerResponsePending = false;
		responseGenerating = false;
		currentResponseId = null;
		lastActivityAt = System.currentTimeMillis();
		// 截断时 response.done 可能先于 speech_started 到达（interrupted 仍 false）；truncated 是服务端权威终态，
		// 据此补置打断状态，让 afterTurn 读到正确的 isInterrupted。已置位则跳过，下一轮 created 会复位。
		if (truncated && !interrupted) {
			interrupted = true;
			turnContext.setInterrupted(true);
			log.info("[Realtime] 本轮响应经服务端截断(用户打断/触顶/出错), 已播音频短于完整文本, 据实补置打断状态, seq={}, 接收={}字节, channel={}",
					responseSeq, receivedBytes, channelName);
		}
		// 推送本轮机器人话语到实时会话（音频与文本对应）。例外：被打断且本轮确实没有任何音频，说明模型只生成了
		// 转写文本却从未发声，用户并未听到，跳过留档并清空 botText 保持“这句话不存在”语义，避免 afterTurn 误读。
		// receivedBytes 只统计经 JVM 转发的音频；customize 下音频不经 JVM（Python 直放）故恒为 0，须再看归档：
		// botAudio 非空即证明已真实播出并留档，被打断的前半句用户确实听到了，同样必须留档供质检。
		if (interrupted && receivedBytes == 0 && (botAudio == null || botAudio.length == 0)) {
			turnContext.setBotText("");
			log.debug("[Realtime] 本轮被打断且无音频下发, 机器人实际未发声, 跳过留档, seq={}, channel={}", responseSeq, channelName);
		} else {
			record(Role.ASSISTANT, botAudio, botText, adapter.getOutputSampleRate(config),
					interrupted, pipeline.isBotArchiveIncomplete());
		}
		// 系统播报轮次（技能 SAY/挂机结束语/转接引导语/开场语/静默提示等）不触发 afterTurn，仅真实对话轮次收尾才评估后置技能
		if (currentResponseSystemDriven) {
			currentResponseSystemDriven = false;
			log.debug("[Realtime] 系统播报轮次收尾, 跳过 afterTurn, seq={}, channel={}", responseSeq, channelName);
		} else if (phase.get() == SessionPhase.CONVERSING) {
			forEachInterceptor(i -> i.afterTurn(turnContext));
		}
		// 字节对账：played<received 属正常（done 后仍有队列余量按节拍播放），丢字只看 dropped（缓冲溢出）
		long played = pipeline.getPlayedBytes() - playedSnapshot;
		long dropped = pipeline.getDroppedBytes() - droppedSnapshot;
		int bytesPerMs = adapter.getOutputSampleRate(config) * 2 / 1000;
		log.debug("[Realtime] 本轮音频对账, 接收={}字节(≈{}ms), done时已投喂={}字节(≈{}ms), 丢弃={}字节(≈{}ms), seq={}",
				receivedBytes, receivedBytes / bytesPerMs, played, played / bytesPerMs, dropped, dropped / bytesPerMs,
				responseSeq);
		// 立即释放本轮大对象引用（PCM 生命周期收敛点，避免滞留到下一轮或整段排队期）
		botAudio = null;
		botText = "";
		turnContext.setBotAudio(null);
		// 远端的 response.done 在音频播完后发送。本地媒体可能还有待播放的音频。
		if (finishedSystemSpeech && phase.get() == SessionPhase.CLOSING && !systemSpeechArmed) {
			closingResponseDone = true;
			if (!pipeline.isBotAudioPlaying()) {
				finishHangup(truncated ? "结束语播报提前终止" : "结束语播报完毕");
			}
		}
	}

	private void handleFunctionCall(FunctionCallRequest request) {
		RealtimeModelSession origin = modelSession;
		if (origin == null || origin.isClosed() || phase.get() != SessionPhase.CONVERSING
				|| interrupted || decisionLease != null) {
			return;
		}
		if (turnContext.getScope() == null) {
			newScope();
		}
		TurnScope scope = turnContext.getScope();
		if (scope == null) {
			return;
		}
		try {
			toolCalls.invoke(request, scope, origin, callback -> {
				List<FunctionCallHandler> matches = functionHandlers.stream().filter(h -> h.supports(request)).toList();
				if (matches.size() != 1) {
					callback.accept(
							FunctionCallResult.fail(request.getCallId(), "{\"error\":\"tool_handler_not_unique\"}"));
					return;
				}
				matches.getFirst().handle(request, turnContext, callback);
			});
		} catch (IllegalArgumentException | IllegalStateException invalid) {
			log.warn("[Realtime] 工具协议校验失败, channel={}", channelName);
			forceHangup();
		}
	}

	// 控制线程：终止 / 挂机 / 转人工

	/** 控制线程认领本次重连，暂停旧模型的音频和轮次动作。 */
	private boolean requestModelReconnect(String reason) {
		if (!sessionStartHandled || modelReconnectAttempted
				|| config.getExecutionMode() != ExecutionMode.JAVA_REALTIME
				|| !phase.compareAndSet(SessionPhase.CONVERSING, SessionPhase.RECONNECTING)) {
			return false;
		}
		modelReconnectAttempted = true;
		// 重连：缓存播放停止且旧 done 失效（跨代次的旧 done 亦被 post 的代次校验丢弃）
		stopCachedPlayback("MODEL_RECONNECT");
		log.warn("[Realtime] 模型服务异常，保留通话并重连, channel={}, generation={}, reason={}",
				channelName, generation, reason);
		try {
			revokeScope();
			pipeline.interrupt();
			pipeline.drainBotAudio();
			if (!signals.offer(SessionSignal.RECONNECT)) {
				forceHangup();
			}
		} catch (RuntimeException failure) {
			log.warn("[Realtime] 模型重连准备失败, channel={}", channelName, failure);
			forceHangup();
		}
		return true;
	}

	/** AGI 线程只更换模型会话，原 AudioSocket、播放器和音频监听继续使用。 */
	boolean reconnectModel() {
		if (phase.get() != SessionPhase.RECONNECTING || support.isHangup()) {
			return false;
		}
		closeModel(true);
		if (isOver() || support.isHangup() || Thread.currentThread().isInterrupted()) {
			return false;
		}
		try {
			pipeline.drainUserAudio();
			openModel(null, true);
			return true;
		} catch (Exception failure) {
			log.warn("[Realtime] 模型重连失败, channel={}", channelName, failure);
			forceHangup();
			return false;
		}
	}

	/**
	 * 模型侧终止（关闭/出错）：转人工拆除期间的回调属预期内自我拆除，忽略；
	 * 播报过渡态期间退化为首要动作——引导语期直接转接、结束语期直接挂机；其余进入终态并唤醒 AGI 主循环
	 */
	private void handleTermination(String scene, String detail) {
		SessionPhase p = phase.get();
		if (p == SessionPhase.TRANSFERRING || p == SessionPhase.RESUMING) {
			log.debug("[Realtime] 转人工拆除模型连接期间的{}回调已忽略==>>{}", scene, detail);
			return;
		}
		// 引导语播报期模型终止：播报已无法继续，退化为直接转接
		if (p == SessionPhase.TRANSFER_ANNOUNCING) {
			log.warn("[Realtime] 转人工播报期间{}, 退化为直接转接, channel={}==>>{}", scene, channelName, detail);
			finishAnnounceAndTransfer();
			return;
		}
		// 结束语播报期模型终止：结束语已无法播完，挂机意图不变，退化为直接挂机
		if (p == SessionPhase.CLOSING) {
			log.warn("[Realtime] 挂机结束语播报期间{}, 退化为直接挂机, channel={}==>>{}", scene, channelName, detail);
			finishHangup("结束语播报期间模型终止, 退化挂机");
			return;
		}
		if (p == SessionPhase.TERMINATED) {
			return;
		}
		log.info("[Realtime] {}, 会话终止, channel={}==>>{}", scene, channelName, detail);
		forceHangup();
	}

	private void handleHangupRequested(String closingMessage, boolean queued) {
		// 仅在 CONVERSING 受理：转人工/回切/收尾/终态期间忽略，靠 CAS 与转人工天然互斥
		if (phase.get() != SessionPhase.CONVERSING) {
			return;
		}
		// 音频保持期间收到挂机请求（INTERCEPT_USER_TEXT + MODEL 规则命中）：丢弃缓冲，模型音频不再播放
		if (audioHoldUntil > 0) {
			releaseAudioHoldInternal(true);
		}
		pendingQueuedSpeak = null;

		// AFTER_TURN 顺延型挂机：模型音频仍在播时入队，等待播完后再执行挂机序列
		if (queued && (responseGenerating || pipeline.isBotAudioPlaying())) {
			log.debug("[Realtime] 队列化挂机入队(模型音频仍在播), channel={}", channelName);
			pendingQueuedSpeak = () -> executeHangupSequence(closingMessage);
			return;
		}
		executeHangupSequence(closingMessage);
	}

	/** 执行挂机序列：CAS 进入 CLOSING → 抢断在途音频 → 播报结束语 → 心跳观测播完后收尾 */
	private void executeHangupSequence(String closingMessage) {
		if (phase.get() != SessionPhase.CONVERSING) {
			return;
		}
		if (Fc.isBlank(closingMessage)) {
			if (!phase.compareAndSet(SessionPhase.CONVERSING, SessionPhase.CLOSING)) {
				return;
			}
			closingStartedAt = System.currentTimeMillis();
			log.info("[Realtime] 技能触发挂机(无结束语), channel={}", channelName);
			finishHangup("技能触发挂机");
			return;
		}
		if (!phase.compareAndSet(SessionPhase.CONVERSING, SessionPhase.CLOSING)) {
			return;
		}
		closingStartedAt = System.currentTimeMillis();
		closingResponseDone = false;
		log.info("[Realtime] 技能触发挂机, 结束语={}, channel={}", closingMessage, channelName);
		// 抢断在途模型响应：结束语独占声道
		suppressModelResponse();
		speakText(closingMessage);
		// 停留在 CLOSING，由巡检心跳观测播完后收尾（无需阻塞等待）
	}

	private void handleTransferRequested(TransferRequested t) {
		TransferRequest request = t.request();
		// 目标非法（既无队列名也无直呼分机）直接忽略
		if (Fc.isNull(request) || (Fc.isBlank(request.queueName()) && Fc.isBlank(request.dialString()))) {
			return;
		}
		// 音频保持期间收到转接请求（INTERCEPT_USER_TEXT + MODEL 规则命中）：丢弃缓冲，模型音频不再播放
		if (audioHoldUntil > 0) {
			releaseAudioHoldInternal(true);
		}
		pendingQueuedSpeak = null;

		// AFTER_TURN 顺延型转接：模型音频仍在播时入队，等待播完后再执行转接序列
		if (t.queued() && (responseGenerating || pipeline.isBotAudioPlaying())) {
			log.debug("[Realtime] 队列化转接入队(模型音频仍在播), channel={}", channelName);
			pendingQueuedSpeak = () -> executeTransferSequence(request, t.announceContent(), t.announceByInstruction());
			return;
		}
		executeTransferSequence(request, t.announceContent(), t.announceByInstruction());
	}

	/** 执行转接序列：有播报则进入 TRANSFER_ANNOUNCING 过渡态，无播报则直接进入 TRANSFERRING */
	private void executeTransferSequence(TransferRequest request, String announceContent,
			boolean announceByInstruction) {
		if (phase.get() != SessionPhase.CONVERSING) {
			return;
		}
		// 配置了转人工前播报：进入播报过渡态，播完（或兜底超时）后再让出通道执行转接
		if (Fc.isNotBlank(announceContent)) {
			// 与挂机竞争同一个“离开 CONVERSING”的迁移：谁先 CAS 成功谁生效，另一个自动落空
			if (!phase.compareAndSet(SessionPhase.CONVERSING, SessionPhase.TRANSFER_ANNOUNCING)) {
				return;
			}
			pendingTransfer = request;
			announceStartedAt = System.currentTimeMillis();
			announceBusySeen = false;
			log.info("[Realtime] 触发转人工(先播报引导语), 目标={}, 超时={}秒, 播报模式={}, channel={}",
					request.target(), request.ringTime(), announceByInstruction ? "指令驱动" : "固定话术", channelName);
			// 抢断在途模型响应：转接引导语独占声道
			suppressModelResponse();
			if (announceByInstruction) {
				speakInstruction(announceContent, announceContent);
			} else {
				speakText(announceContent);
			}
			// 停留在 TRANSFER_ANNOUNCING，由巡检心跳观测播完后执行转接
			return;
		}
		// 无播报：直接让出通道执行转接
		if (!phase.compareAndSet(SessionPhase.CONVERSING, SessionPhase.TRANSFERRING)) {
			return;
		}
		log.info("[Realtime] 触发转人工, 目标={}, 超时={}秒, channel={}", request.target(), request.ringTime(), channelName);
		doTransfer(request);
	}

	/**
	 * 让出通道执行真正转接：停心跳、抢断在途音频、关闭模型会话，投递 TRANSFER 信号交 AGI 主线程执行阻塞的 Queue()/Dial()。
	 * <br/>
	 * 调用前须已完成 →{@link SessionPhase#TRANSFERRING} 的 CAS 迁移（无播报路径由 {@link #handleTransferRequested} 迁移，
	 * 播报路径由 {@link #finishAnnounceAndTransfer} 迁移），据此与挂机/回切天然互斥。底层动作均幂等，退化路径重复调用安全。
	 */
	private void doTransfer(TransferRequest request) {
		revokeScope();
		stopCachedPlayback("TRANSFER");
		// 转接期间由坐席/队列音乐接管，停心跳、抢断在途音频、关闭模型会话让出通道
		stopTicker();
		try {
			pipeline.suspend();
			if (modelSession instanceof CustomizeRealtimeSession remote && !remote.suspendForTransfer()) {
				requestTerminalHangup();
				return;
			}
			closeModel();
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			requestTerminalHangup();
			return;
		} catch (RuntimeException e) {
			forceHangup();
			return;
		}
		// 释放半轮留档大对象（转接可能持续数十秒，不应白白占着内存）
		botAudio = null;
		botText = "";
		turnContext.setBotAudio(null);
		// 交由 AGI 主线程执行阻塞的 Queue()/Dial()
		transferRequest.set(request);
		signals.offer(SessionSignal.TRANSFER);
	}

	/**
	 * 播报过渡态收尾执行转接：心跳观测播完、绝对超时兜底、模型终止退化三条路径均汇聚于此，
	 * 靠 →{@link SessionPhase#TRANSFERRING} 的 CAS 保证仅首个成功者执行一次转接（其余自动落空）。
	 */
	private void finishAnnounceAndTransfer() {
		TransferRequest req = pendingTransfer;
		if (Fc.isNull(req)) {
			return;
		}
		if (!phase.compareAndSet(SessionPhase.TRANSFER_ANNOUNCING, SessionPhase.TRANSFERRING)) {
			return;
		}
		pendingTransfer = null;
		log.info("[Realtime] 转人工播报完毕, 让出通道执行转接, 目标={}, channel={}", req.target(), channelName);
		doTransfer(req);
	}

	/**
	 * 转人工结束后把通道接回 AI 客服（仅 AGI 主线程调用）
	 * <br/>
	 * 通道相关重建（媒体流 + 模型连接）必须在持有通道的 AGI 线程执行；重建成功后把"复位轮次状态 +
	 * 绑定新会话 + 进入 CONVERSING"交回控制线程（{@link Resumed} 事件），保证 modelSession 单写与状态一致。
	 *
	 * @return true=已回切（或回切事件已投递），主循环继续等待；false=通道已挂断或回切失败，主循环收尾
	 */
	public boolean resumeAfterTransfer(TransferOutcome outcome) {
		if (support.isHangup()) {
			return false;
		}
		// 从 TRANSFERRING 抢占进入 RESUMING：期间模型终止回调、挂机/转人工请求均被阶段守卫忽略
		if (!phase.compareAndSet(SessionPhase.TRANSFERRING, SessionPhase.RESUMING)) {
			return false;
		}
		try {
			pipeline.resume(support);
		} catch (Exception e) {
			log.warn("[Realtime] 回切重建媒体流异常, 退化为挂机, channel={}==>>{}", channelName, e.getMessage());
			failResume(null);
			return false;
		}
		// 媒体流先就绪：模型连接一旦建立即可能回调音频事件，播放链路必须已可用
		try {
			openModel(outcome, false);
		} catch (Exception e) {
			log.warn("[Realtime] 回切重建模型连接失败, 退化为挂机, channel={}==>>{}", channelName, e.getClass().getSimpleName());
			failResume(null);
			return false;
		}
		// 交回控制线程完成状态复位与 CONVERSING 迁移（FIFO 保证早于新会话的任何模型事件被处理）
		return true;
	}

	/** 回切失败退化：关闭半成品会话 → 挂机 → 终态 → 唤醒主循环（运行在 AGI 线程） */
	private void failResume(RealtimeModelSession halfBuilt) {
		if (Fc.notNull(halfBuilt)) {
			try {
				halfBuilt.close();
			} catch (Exception ignore) {
				// 关闭失败无需处理，通道即将挂断
			}
		}
		forceHangup();
	}

	/** 控制线程：回切收尾——复位轮次状态、绑定新会话、进入 CONVERSING、重启心跳、播报承接 */
	private void handleResumed(RealtimeModelSession newModelSession, TransferOutcome outcome) {
		if (!phase.compareAndSet(SessionPhase.RESUMING, SessionPhase.CONVERSING)) {
			newModelSession.close();
			return;
		}
		resetTurnState();
		int count = ++transferCount;
		turnContext.setTransferCount(count);
		newScope();
		forEachInterceptor(i -> i.onSessionResumed(turnContext));
		// 心跳换新实例重启：旧实例已随转人工停止
		startTicker();
		log.info("[Realtime] 已回切 AI 客服, 坐席接听={}, 第{}次转人工, channel={}",
				outcome.answered(), count, channelName);
		speakResumePrompt(outcome);
	}

	private void handleModelReconnected() {
		resetTurnState();
		if (!phase.compareAndSet(SessionPhase.RECONNECTING, SessionPhase.CONVERSING)) {
			return;
		}
		newScope();
		log.info("[Realtime] 模型重连成功，继续原通话, channel={}, generation={}", channelName, generation);
		speakText("刚才语音服务短暂中断，请您再说一遍。");
	}

	/** 清理上一模型连接遗留的轮次状态。 */
	private void resetTurnState() {
		stopCachedPlayback("TURN_RESET");
		interrupted = false;
		pendingIntercept = false;
		speakerResponsePending = false;
		responseGenerating = false;
		userSpeaking = false;
		botAudio = null;
		botText = "";
		turnContext.setInterrupted(false);
		turnContext.setBotAudio(null);
		turnContext.setBotText(null);
		idleCount = 0;
		closingStartedAt = 0;
		closingResponseDone = false;
		// 复位转人工播报过渡态字段（回切后重新进入 CONVERSING，清理上一次播报残留）
		pendingTransfer = null;
		announceStartedAt = 0;
		announceBusySeen = false;
		// 复位技能播报时序控制字段（回切后新轮次从干净状态开始）
		audioHoldUntil = 0;
		audioHoldPrearm = false;
		audioHoldBuffer.reset();
		pendingQueuedSpeak = null;
		systemSpeechArmed = false;
		currentResponseSystemDriven = false;
		turnReqId = null;
		turnUtteranceId = null;
		turnClaimed = false;
		currentResponseId = null;
		decisionDeadlineNanos = 0;
		lastActivityAt = System.currentTimeMillis();
	}

	// 控制线程：静默巡检 / 结束语收尾

	private void handleIdleTick() {
		SessionPhase p = phase.get();
		if (p == SessionPhase.CLOSING) {
			closingTick();
			return;
		}
		if (p == SessionPhase.TRANSFER_ANNOUNCING) {
			transferAnnounceTick();
			return;
		}
		if (p != SessionPhase.CONVERSING) {
			return;
		}
		// 音频保持超时释放（MODEL 规则异步判定窗口到期，未命中则恢复缓冲投喂）
		checkAudioHoldExpiry();
		// 队列化播报：模型音频播完后接续执行（AFTER_TURN 顺延型场景）
		flushPendingQueuedSpeak();

		var idle = config.getRuntimeConfig().getIdle();
		if (idle.getTimeoutMs() <= 0) {
			return;
		}
		long now = System.currentTimeMillis();
		// 收号期间用户以按键交互（非语音），视为活跃，避免静默引导打断收号
		boolean busy = userSpeaking || responseGenerating || pipeline.isBotAudioPlaying() || digitCollecting;
		if (busy) {
			lastActivityAt = now;
			return;
		}
		if (now - lastActivityAt < idle.getTimeoutMs()) {
			return;
		}
		// 静默超时：复位计时防连续触发，按连续次数决定引导或挂机
		lastActivityAt = now;
		idleCount++;
		if (idle.getHangupCount() > 0 && idleCount >= idle.getHangupCount()) {
			log.info("[Realtime] 连续静默{}次达到挂机阈值, 播报结束语, channel={}", idleCount, channelName);
			enterClosing();
		} else {
			log.info("[Realtime] 用户静默超时(第{}次), 播报引导语, channel={}", idleCount, channelName);
			speakInstruction(config.getIdlePromptInstruction(), idle.getPrompt());
		}
	}

	/** 进入结束语阶段（静默挂机路径）：CAS 迁移，与技能挂机/转人工互斥 */
	private void enterClosing() {
		if (!phase.compareAndSet(SessionPhase.CONVERSING, SessionPhase.CLOSING)) {
			return;
		}
		closingStartedAt = System.currentTimeMillis();
		closingResponseDone = false;
		suppressModelResponse();
		var hangupText = config.getRuntimeConfig().getIdle().getHangupText();
		if (!hangupText.isBlank()) {
			speakText(hangupText);
		} else {
			speakInstruction(config.getIdleClosingInstruction(), config.getIdleClosingFallback());
		}
	}

	/**
	 * 结束语阶段收尾判定：绝对超时兜底优先于活跃判定，busy 信号异常恒真时也不饿死挂机。
	 */
	private void closingTick() {
		long now = System.currentTimeMillis();
		if (now - closingStartedAt >= CLOSING_MAX_WAIT_MS) {
			finishHangup("结束语阶段等待超时(" + CLOSING_MAX_WAIT_MS + "ms), 强制挂机");
			return;
		}
		if (closingResponseDone && !responseGenerating && !pipeline.isBotAudioPlaying()) {
			finishHangup("结束语播报完毕");
		}
	}

	/**
	 * 转人工播报阶段收尾判定：绝对超时兜底优先于活跃判定，busy 信号异常恒真时也不饿死转接
	 * （与 {@link #closingTick()} 对称，同属巡检心跳驱动的关键动作收尾）。
	 */
	private void transferAnnounceTick() {
		long now = System.currentTimeMillis();
		if (now - announceStartedAt >= TRANSFER_ANNOUNCE_MAX_WAIT_MS) {
			log.warn("[Realtime] 转人工播报等待超时({}ms), 强制执行转接, channel={}", TRANSFER_ANNOUNCE_MAX_WAIT_MS, channelName);
			finishAnnounceAndTransfer();
			return;
		}
		boolean busy = responseGenerating || pipeline.isBotAudioPlaying();
		if (busy) {
			announceBusySeen = true;
			return;
		}
		if (announceBusySeen) {
			finishAnnounceAndTransfer();
		}
	}

	/** 收尾挂机：挂机动作 → 终态 → 唤醒 AGI 主循环 */
	private void finishHangup(String reason) {
		if (phase.get() == SessionPhase.TERMINATED) {
			return;
		}
		log.info("[Realtime] {}, 挂断通话, channel={}", reason, channelName);
		forceHangup();
	}

	// 播报 / 打断 / 挂机底层动作（控制线程或 AGI 线程，均用快照）

	private void handleGreetingCheck() {
		if (phase.get() != SessionPhase.CONVERSING) {
			return;
		}
		if (userSpokeFirst) {
			log.info("[Realtime] 用户已先开口, 跳过开场播报, channel={}", channelName);
			return;
		}
		if (config.hasGreeting()) {
			speakText(config.getGreeting());
			return;
		}
		RealtimeModelSession session = modelSession;
		if (Fc.isNull(session) || session.isClosed()) {
			log.warn("[Realtime] 模型会话不可用, 跳过模型主动开场, channel={}", channelName);
			return;
		}
		speakerResponsePending = true;
		try {
			session.startConversation();
		} catch (UnsupportedOperationException unsupported) {
			log.debug("[Realtime] 模型未提供主动开场，等待用户发言, channel={}", channelName);
		}
	}

	private void speakResumePrompt(TransferOutcome outcome) {
		if (outcome.answered()) {
			speakInstruction(config.getResumeAnsweredInstruction(), config.getResumeAnsweredFallback());
			return;
		}
		speakInstruction(config.getResumeUnansweredInstruction(), config.getResumeUnansweredFallback());
	}

	/** 推送文本给模型朗读（原文播报，走正常响应链路，可被打断） */
	private void speakText(String text) {
		speakText(text, false);
	}

	private void speakText(String text, boolean skill) {
		if (isOver()) {
			return;
		}
		RealtimeModelSession session = modelSession;
		if (Fc.isNull(session) || session.isClosed()) {
			log.warn("[Realtime] 模型会话不可用, 跳过文本朗读, channel={}", channelName);
			return;
		}
		// 标记下一轮响应为系统播报：其 response.done 跳过 afterTurn
		systemSpeechArmed = true;
		if (skill) {
			session.speakSkillText(text);
		} else {
			session.speakText(text, phase.get() != SessionPhase.CLOSING);
		}
	}

	/** 注入系统指令驱动模型生成一轮播报，不支持指令的模型退化为朗读兜底文案 */
	private void speakInstruction(String instruction, String fallbackText) {
		if (isOver()) {
			return;
		}
		if (Fc.isBlank(instruction)) {
			if (Fc.isBlank(fallbackText)) {
				throw new IllegalStateException("宿主未提供播报文本");
			}
			speakText(fallbackText);
			return;
		}
		RealtimeModelSession session = modelSession;
		if (Fc.isNull(session) || session.isClosed()) {
			log.warn("[Realtime] 模型会话不可用, 跳过指令播报, channel={}", channelName);
			return;
		}
		// 标记下一轮响应为系统播报（同 speakText）
		systemSpeechArmed = true;
		try {
			session.speakInstruction(instruction, phase.get() != SessionPhase.CLOSING);
		} catch (UnsupportedOperationException e) {
			session.speakText(fallbackText, phase.get() != SessionPhase.CLOSING);
		}
	}

	// customize 控制面授权下发（端对端厂商恒为 no-op）

	/** 下发用户发言授权裁决（turn.decision）。reqId 为 null（端对端厂商路径）时整体跳过，保证 DashScope 零行为变化。 */
	private void emitTurnDecision(String reqId, String utteranceId, String decision) {
		if (reqId == null) {
			return;
		}
		RealtimeModelSession session = modelSession;
		if (Fc.notNull(session) && !session.isClosed()) {
			session.emitTurnDecision(reqId, utteranceId, decision);
		}
	}

	/** 下发正式响应准入确认（response.accepted）。responseId 为 null（端对端厂商路径）时整体跳过。 */
	private void emitResponseAccepted(String reqId, String responseId, boolean accepted,
			long turnSeq, String gate, String reasonCode) {
		if (responseId == null) {
			return;
		}
		RealtimeModelSession session = modelSession;
		if (Fc.notNull(session) && !session.isClosed()) {
			session.emitResponseAccepted(reqId, responseId, accepted, turnSeq, gate, reasonCode);
		}
	}

	/** 下发播放门控释放/丢弃（cmd.playback_gate）。utteranceId 为 null（端对端厂商路径）时整体跳过。 */
	private void emitPlaybackGate(String utteranceId, String responseId, String gate) {
		if (utteranceId == null) {
			return;
		}
		RealtimeModelSession session = modelSession;
		if (Fc.notNull(session) && !session.isClosed()) {
			session.emitPlaybackGate(utteranceId, responseId, gate);
		}
	}

	/** 取消模型当前生成（打断兜底，快照读防 NPE） */
	private void cancelModelResponse() {
		RealtimeModelSession session = modelSession;
		if (Fc.notNull(session)) {
			session.cancelResponse();
		}
	}

	/**
	 * 技能播报抢断：打断仍在生成/播放的模型自动应答，防止双音频流叠加；无在途响应时为空操作。
	 */
	private void suppressModelResponse() {
		// 打断：技能播报/挂机/转接等抢断在途音频时，缓存播放一并停止且旧 done 失效
		stopCachedPlayback("SUPPRESSED");
		// 在途判定：responseGenerating（生成中未落地）或 isBotAudioPlaying（真实音频，非补静音帧的 isPlaying）
		boolean inFlight = responseGenerating || pipeline.isBotAudioPlaying();
		// pendingIntercept=true 表示刚拦截一句话，VAD 自动应答很可能在途（response.created 未抵达，inFlight 为假），
		// 也需抢断；在途取消的协议竞态由 cancelResponse() 内部按自身状态处理。
		if (!inFlight && !pendingIntercept) {
			return;
		}
		log.info("[Realtime] 技能播报抢断模型在途响应, channel={}", channelName);
		interrupted = true;
		turnContext.setInterrupted(true);
		pipeline.interrupt();
		cancelModelResponse();
	}

	// 技能播报时序控制（音频保持 + 队列化播报）

	/**
	 * 处理音频保持请求：设置保持截止时间，窗口内模型音频缓冲不投喂。
	 * 多次请求取最长窗口（后到的 timeoutMs 更大时延长保持）。
	 *
	 * @param prearm true=预置窗口（转写到达前垫的），最终转写到达时保留并由正式判定接管；
	 *               false=正式窗口（原有语义，最终转写按上一轮保持丢弃后由拦截链重新请求）
	 */
	private void handleAudioHoldRequested(long timeoutMs, boolean prearm) {
		long newUntil = System.currentTimeMillis() + timeoutMs;
		if (newUntil > audioHoldUntil) {
			audioHoldUntil = newUntil;
			log.debug("[Realtime] 音频保持已激活, 窗口={}ms, 预置={}, channel={}", timeoutMs, prearm, channelName);
		}
		if (prearm) {
			audioHoldPrearm = true;
		}
	}

	/**
	 * 释放音频保持
	 *
	 * @param discard true=丢弃缓冲（技能命中，取消模型响应）；false=释放缓冲到 pacer（超时/未命中，恢复正常播放）
	 */
	private void releaseAudioHoldInternal(boolean discard) {
		// customize：仅在确有播放保持时下发 playback_gate（命中→discard／超时未命中→release），通知 Python 侧
		// 放行或丢弃暂存候选音频；端对端厂商 turnUtteranceId 为 null，emitPlaybackGate 整体跳过，本地缓冲逻辑不变。
		boolean wasHeld = audioHoldUntil > 0;
		audioHoldUntil = 0;
		audioHoldPrearm = false;
		if (wasHeld) {
			emitPlaybackGate(turnUtteranceId, currentResponseId, discard ? "discard" : "release");
		}
		if (discard) {
			int discarded = audioHoldBuffer.size();
			audioHoldBuffer.reset();
			if (discarded > 0) {
				log.debug("[Realtime] 音频保持释放(丢弃), 丢弃缓冲={}字节, channel={}", discarded, channelName);
			}
			return;
		}
		if (audioHoldBuffer.size() > 0) {
			byte[] buffered = audioHoldBuffer.toByteArray();
			audioHoldBuffer.reset();
			pipeline.feedBotAudio(buffered);
			log.debug("[Realtime] 音频保持释放(补投), 缓冲={}字节, channel={}", buffered.length, channelName);
		}
	}

	/** 音频保持超时策略：默认沿用旧行为（超时释放）；医疗门控可切换为超时丢弃并播放安全兜底。 */
	private volatile boolean failClosedAudioHold;
	private volatile String failClosedAudioFallback;

	/** 默认 false，未接入医疗门控的会话完全保持原超时释放行为。 */
	public void setFailClosedAudioHold(boolean failClosed) {
		this.failClosedAudioHold = failClosed;
	}

	/** 医疗门控超时且审核器未先行兜底时，确保丢弃候选后仍有安全提示，不留下无声通话。 */
	public void setFailClosedAudioFallback(String fallbackText) {
		this.failClosedAudioFallback = fallbackText;
	}

	/** 巡检心跳：普通会话超时释放；医疗门控超时丢弃候选并由安全兜底接管。 */
	private void checkAudioHoldExpiry() {
		if (decisionLease == null && audioHoldUntil > 0 && System.currentTimeMillis() >= audioHoldUntil) {
			log.debug("[Realtime] 音频保持窗口到期, 释放策略={}, channel={}", failClosedAudioHold ? "FAIL_CLOSED" : "RELEASE",
					channelName);
			if (failClosedAudioHold) {
				releaseAudioHoldInternal(true);
				if (Fc.isNotBlank(failClosedAudioFallback)) {
					speakText(failClosedAudioFallback, true);
				}
			} else {
				releaseAudioHoldInternal(false);
			}
		}
	}

	// 缓存音频独立播放（系统替换 / 保留候选）

	/**
	 * 处理缓存音频播报请求（控制线程）：采样率严格守卫 →（系统替换：丢弃保持、取消并作废候选）→ 20ms 分块独立播放。
	 * <p>
	 * 媒体管道没有播放完成回调，done 只能按“字节时长 + 尾部余量”有界估算，故留痕完成按估算、打断按截断。
	 */
	private void handleCachedPcm(byte[] pcm, String text, String label, boolean systemReplacement) {
		String kind = systemReplacement ? CACHED_KIND_REPLACE : CACHED_KIND_BUFFER;
		Integer outputRate = adapter.getOutputSampleRate(config);
		if (outputRate == null || outputRate != CACHED_PCM_SAMPLE_RATE
				|| pcm == null || pcm.length == 0 || pcm.length % 2 != 0 || pcm.length > CACHED_PCM_MAX_BYTES) {
			// 严格守卫：非 24kHz 输出（或 PCM 非法/超限）一律退化为模型朗读，绝不直通缓存音频
			log.warn("[Realtime] 缓存音频播报退化为模型朗读, kind={}, 输出采样率={}, 字节={}, channel={}",
					kind, outputRate, pcm == null ? -1 : pcm.length, channelName);
			speak(text);
			return;
		}
		// 上一段缓存播放让位：系统替换同时清空管道；缓冲播报不打断管道，避免误伤已放行的候选音频
		stopCachedPlayback("REPLACED", systemReplacement);
		if (systemReplacement) {
			// 系统替换：丢弃保持缓冲，取消在途候选并作废尚未到达的候选响应，再独立播放
			if (audioHoldUntil > 0) {
				releaseAudioHoldInternal(true);
			}
			pendingQueuedSpeak = null;
			pendingIntercept = true;
			suppressModelResponse();
		}
		long playbackId = cachedPlaybackSeq.incrementAndGet();
		long durationMs = pcm.length * 1000L / (CACHED_PCM_SAMPLE_RATE * 2L);
		long now = System.currentTimeMillis();
		CachedPlayback playback = new CachedPlayback(playbackId, kind, label, text, pcm, now,
				now + durationMs + CACHED_PLAYBACK_TAIL_MS);
		activeCachedPlayback.set(playback);
		try {
			for (int offset = 0; offset < pcm.length; offset += CACHED_PCM_CHUNK_BYTES) {
				pipeline.feedBotAudio(java.util.Arrays.copyOfRange(pcm, offset,
						Math.min(pcm.length, offset + CACHED_PCM_CHUNK_BYTES)));
			}
		} catch (RuntimeException failure) {
			log.warn("[Realtime] 缓存音频投喂失败, playbackId={}, channel={}==>>{}", playbackId, channelName,
					failure.getMessage());
			stopCachedPlayback("FEED_FAILED");
			return;
		}
		final long sourceGeneration = generation;
		DELAY_SCHEDULER.schedule(() -> {
			// 已停止/被替换的旧播放不再投递 done（handler 仍按 playbackId 二次校验）
			CachedPlayback active = activeCachedPlayback.get();
			if (active == null || active.playbackId() != playbackId) {
				return;
			}
			post(sourceGeneration, new SessionEvent.CachedPlaybackDone(playbackId));
		}, durationMs + CACHED_PLAYBACK_TAIL_MS, TimeUnit.MILLISECONDS);
		log.info("[Realtime] 缓存音频独立播放开始, kind={}, label={}, playbackId={}, 字节={}(≈{}ms), channel={}",
				kind, label, playbackId, pcm.length, durationMs, channelName);
	}

	/** 停止缓存播放：认领当前播放、停止管道输出、按打断留痕，旧 done 因序号失效。 */
	private void stopCachedPlayback(String reason) {
		stopCachedPlayback(reason, true);
	}

	private void stopCachedPlayback(String reason, boolean interruptPipeline) {
		CachedPlayback playback = activeCachedPlayback.getAndSet(null);
		if (playback == null) {
			return;
		}
		if (interruptPipeline) {
			try {
				pipeline.interrupt();
			} catch (RuntimeException failure) {
				log.warn("[Realtime] 缓存音频停止时打断管道失败, channel={}==>>{}", channelName, failure.getMessage());
			}
		}
		recordCachedPlayback(playback, true);
		log.info("[Realtime] 缓存音频播放停止, kind={}, label={}, playbackId={}, reason={}, channel={}",
				playback.kind(), playback.label(), playback.playbackId(), reason, channelName);
	}

	/** done 认领：playbackId 与当前在播不一致即视为旧 done，不产生任何效果。 */
	private void finishCachedPlayback(long playbackId) {
		CachedPlayback playback = activeCachedPlayback.get();
		if (playback == null || playback.playbackId() != playbackId) {
			log.debug("[Realtime] 缓存播放完成事件已失效(旧done), playbackId={}, channel={}", playbackId, channelName);
			return;
		}
		if (!activeCachedPlayback.compareAndSet(playback, null)) {
			return;
		}
		boolean stillPlaying = pipeline.isBotAudioPlaying();
		recordCachedPlayback(playback, false);
		if (stillPlaying) {
			log.warn("[Realtime] 缓存播放估算完成时管道仍在播(估算偏短/投喂线程滞后), kind={}, label={}, playbackId={}, channel={}",
					playback.kind(), playback.label(), playbackId, channelName);
		}
	}

	/** 缓存播放留痕：文本带种类与标签前缀，与候选（纯 botText）可区分。 */
	private void recordCachedPlayback(CachedPlayback playback, boolean truncated) {
		String trace = cachedTraceText(playback.kind(), playback.label(), playback.text());
		try {
			record(Role.ASSISTANT, playback.pcm(), trace, CACHED_PCM_SAMPLE_RATE, truncated, false);
		} catch (RuntimeException failure) {
			log.warn("[Realtime] 缓存播放留痕失败, playbackId={}, channel={}==>>{}", playback.playbackId(), channelName,
					failure.getMessage());
		}
	}

	private static String cachedTraceText(String kind, String label, String text) {
		String tag = Fc.isBlank(label) ? kind : kind + ":" + label;
		return "[" + tag + "] " + (text == null ? "" : text);
	}

	/**
	 * 队列化固定文本播报（AFTER_TURN 顺延型）：
	 * 模型音频仍在播时入队等待，播完后由巡检心跳触发执行；无音频在播则立即执行。
	 */
	private void handleSkillSpeakQueued(String text) {
		if (responseGenerating || pipeline.isBotAudioPlaying()) {
			log.debug("[Realtime] 队列化播报入队(模型音频仍在播), channel={}", channelName);
			pendingQueuedSpeak = () -> speakText(text, true);
			return;
		}
		speakText(text, true);
	}

	/**
	 * 队列化指令驱动播报（AFTER_TURN 顺延型）：
	 * 模型音频仍在播时入队等待，播完后由巡检心跳触发执行；无音频在播则立即执行。
	 */
	private void handleSkillInstructQueued(String instruction, String fallbackText) {
		if (responseGenerating || pipeline.isBotAudioPlaying()) {
			log.debug("[Realtime] 队列化指令播报入队(模型音频仍在播), channel={}", channelName);
			pendingQueuedSpeak = () -> speakInstruction(instruction, fallbackText);
			return;
		}
		speakInstruction(instruction, fallbackText);
	}

	/** 巡检心跳：队列化播报触发（模型音频播完后接续执行 AFTER_TURN 顺延型播报） */
	private void flushPendingQueuedSpeak() {
		if (Fc.isNull(pendingQueuedSpeak)) {
			return;
		}
		if (responseGenerating || pipeline.isBotAudioPlaying()) {
			return;
		}
		Runnable action = pendingQueuedSpeak;
		pendingQueuedSpeak = null;
		log.info("[Realtime] 模型音频播完, 执行队列化播报, channel={}", channelName);
		action.run();
	}

	/** 关闭并清空模型会话（快照后置 null，避免并发读旧引用） */
	private void closeModel() {
		closeModel(false);
	}

	private void closeModel(boolean abort) {
		RealtimeModelSession session;
		PreparedModelListener listener;
		synchronized (this) {
			listener = modelListener;
			modelListener = null;
			session = modelSession;
			modelSession = null;
		}
		SpeakerGate gate = speakerGate;
		speakerGate = null;
		VoxLockExtractor extractor = voxLockExtractor;
		voxLockExtractor = null;
		gatedModelInputReady = false;
		if (extractor != null) {
			extractor.close();
		}
		if (gate != null) {
			gate.close();
		}
		if (listener != null) {
			listener.close();
		}
		if (session != null) {
			if (abort && session instanceof GatedRealtimeModel gated) {
				gated.abortTransport();
			}
			java.util.concurrent.Future<?> closing = null;
			boolean interruptedOnEntry = Thread.interrupted();
			try {
				closing = LIFECYCLE_TASKS.submit(session::close);
				closing.get(5, TimeUnit.SECONDS);
			} catch (InterruptedException interrupted) {
				Thread.currentThread().interrupt();
			} catch (Exception failure) {
				log.warn("[Realtime] 模型关闭未确认完成, sessionId={}, error={}", sessionId, failure.getClass().getSimpleName());
			} finally {
				if (closing != null && !closing.isDone()) {
					closing.cancel(true);
				}
				if (interruptedOnEntry) {
					Thread.currentThread().interrupt();
				}
			}
		}
	}

	/**
	 * 立即挂机：登记 AMI 请求并唤醒 AGI Runner，资源释放由 Runner 的 finally 完成。
	 * <p>
	 * 请求先于模型关闭，避免关闭回调抢先唤醒 Runner 而遗漏挂机登记。
	 * <p>
	 * 带外挂机原因：AGI 命令通道正被 EXEC AudioSocket 占用，AGI HANGUP 在此期间无法被 Asterisk 处理。
	 */
	private void hangupNow() {
		// 先登记带外请求再唤醒 AGI；资源释放统一由 Runner 收尾，避免关闭回调抢先退出。
		try {
			hangupController.request();
		} finally {
			signals.offer(SessionSignal.OVER);
		}
	}

	public void armRemoteMediaDeadline() {
		if (modelSession instanceof CustomizeRealtimeSession remote) {
			remote.armMediaDeadline(this::requestTerminalHangup);
		}
	}

	public void remoteMediaClosed() {
		if (modelSession instanceof CustomizeRealtimeSession remote) {
			remote.mediaClosedForTransfer();
		}
	}

	/** Runner 的所有退出路径统一登记挂机，包括准备失败及无恢复转接。 */
	public void requestTerminalHangup() {
		phase.set(SessionPhase.TERMINATED);
		revokeScope();
		hangupNow();
	}

	/** 由 Runner 在原 AGI 线程执行，AMI 失败或超时后才认领 AGI 兜底。 */
	public void completeHangup() {
		try {
			hangupController.completeOnOwnerThread();
			termination.complete(null);
		} catch (RuntimeException e) {
			termination.completeExceptionally(e);
			throw e;
		}
	}

	private void record(Role role, byte[] pcm, String text, int sampleRate, boolean truncated, boolean incomplete) {
		recorder.record(new TurnRecord(sessionId, generation, turnContext.getUtteranceId(),
				turnContext.getTurnSeq().get(), role, text, pcm, sampleRate, truncated, incomplete,
				truncated ? Playback.INTERRUPTED : Playback.UNKNOWN));
	}

	// 巡检心跳启停 / 拦截器工具

	private synchronized void startTicker() {
		if (isOver()) {
			return;
		}
		stopTicker();
		RealtimeIdleMonitor monitor = new RealtimeIdleMonitor(channelName, () -> post(IDLE_TICK));
		this.ticker = monitor;
		monitor.start();
	}

	private synchronized void stopTicker() {
		RealtimeIdleMonitor monitor = ticker;
		ticker = null;
		if (Fc.notNull(monitor)) {
			monitor.stop();
		}
	}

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
