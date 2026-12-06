package com.qidiangk.smart.voice.realtime.remoteagent;

import cn.hutool.core.util.IdUtil;
import cn.hutool.json.JSONUtil;
import com.qidiangk.smart.voice.realtime.routing.RealtimeNodeIdentity;
import com.qidiangk.smart.voice.realtime.integration.livekit.LiveKitClient;
import com.qidiangk.smart.voice.realtime.remoteagent.protocol.ControlCodec;
import com.qidiangk.smart.voice.realtime.remoteagent.protocol.ControlMessages;
import com.qidiangk.smart.voice.realtime.remoteagent.ws.CustomizeWsBinder;
import com.qidiangk.smart.voice.realtime.remoteagent.ws.WsInboundListener;
import com.qidiangk.smart.voice.realtime.function.FunctionCallRequest;
import com.qidiangk.smart.voice.realtime.model.RealtimeModelSession;
import com.qidiangk.smart.voice.realtime.model.RealtimeSessionConfig;
import com.qidiangk.smart.voice.realtime.model.RealtimeSessionListener;
import lombok.extern.slf4j.Slf4j;
import top.jpower.core.util.utils.Fc;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeoutException;
import java.util.Queue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * customize 端对端实时会话的 <b>owner 侧编排</b>（方案 §6.2／§6.3）。Java 是控制面服务端、Python（smart-voice-agent）是客户端；
 * 本类同时实现 {@link RealtimeModelSession}（供 jar {@code RealtimeCallSession} 编排）与 {@link WsInboundListener}
 * （供 {@link CustomizeWsBinder} 回调已裁决的控制事件），把 WS／中继／令牌细节挡在 binder 之外，只关注会话 FSM。
 * <p>
 * <b>启动就绪（{@link #connect()}，AGI 线程同步，§6.2 step1-4）</b>：owner 注册（订阅上行，先于派发）→ CreateRoom →
 * CreateDispatch（metadata 仅携 sessionId＋短时 bootstrap）→ 等 {@code session.prepared}（Python 预热连房并启动 AudioSocket 监听）。
 * {@code connect()} 返回后 {@code openModel} 启动控制线程。阻塞的 {@code EXEC AudioSocket} 由 {@code CustomizeRemoteMedia.awaitSignal} 执行
 * （AGI 主循环），{@code session.media_ready} 到达前系统播报经 {@link #sendSpeak} 缓冲、到达后统一冲刷（§6.2 step5-7 顺序）。
 * 启动总期限默认 30s，任一步失败按已取得资源逆序清理（L389）。
 * <p>
 * <b>turn-gating（MVP 硬性要求）</b>：Python 在 {@code turn.user_final} 后阻塞等 {@code turn.decision}、在
 * {@code response.created} 后阻塞等 {@code response.accepted}，系统播报亦需 {@code response.accepted}；owner 是裁决权威，
 * Python 绝不因本地等待超时自行放行。jar 侧 {@code RealtimeCallSession} 经 {@link #emitTurnDecision}／
 * {@link #emitResponseAccepted}／{@link #emitPlaybackGate} 下发授权（连 greeting 都需 response.accepted 才能发声）。
 * <p>
 * <b>音频不经 JVM</b>（§6.1 L365）：{@link #appendAudio} 为 no-op，下行只有 JSON 控制帧。
 * <p>
 * <b>§7 转人工恢复（已实现）</b>：generation 由 {@link RealtimeSessionConfig#getGeneration()} 注入（jar {@code openModel} 每代次递增），
 * {@link #connect()} 据代次分流——fresh（gen==1）建房＋hello；resume（gen&gt;1）按房间健康探测走复用／重派／重建并下发
 * {@code cmd.resume}（{@code nextGeneration==generation}、{@code envelope.generation==generation-1}）；{@link #close()} 在转人工暂停态
 * <b>保留</b>房间而非释放（供回切复用），控制 WS 断连后由有界重连看门狗（{@value #RECONNECT_WATCHDOG_MS}ms）兜底收敛，杜绝房间泄漏。
 * <b>§6.4 轮次 PCM 归档（已实现）</b>：{@code audio.start} 描述符经 {@link #onControlFrame} 登记段、二进制 PCM 帧经
 * {@link #onPcmFrame} 归集、{@code audio.end} 按块数／字节数／内容摘要对账，三者汇入 {@link CustomizeRoomDialer#pcmArchive()}
 * （跨 generation 存活于拨号器），jar {@code record()} 经媒体策略 {@code drain*Audio} 取用。音频不经中继，故仅 holder==owner 时
 * 有 PCM；跨节点时对账失败如实标记 incomplete，只留转写文本而绝不伪造 PCM（§6.4 L414）。
 * <b>§6.3 重连对齐（已实现）</b>：{@code onWsBound(fresh=false)} 下发的 {@code session.resync} 回放<b>真实</b>状态——
 * FSM 相位（{@link #currentPhase()}）、上行消息水位（{@link #upSeq}，本 epoch 消费到的最高信封 seq）、命令结果账本
 * （{@link #commandLedger}：下发即登记 {@code accepted}、{@code command.ack} 更新终态）与最近一次播放授权
 * （{@link #playbackResponseId}／{@link #playbackGate}），令 Python 重连后<b>不重播 greeting、不重跑工具</b>且 hold/release
 * 状态收敛。resync 的 {@code context} 仍恒为空：控制 WS 重连只会回到<b>同一个</b> agent 进程（重连令牌按连接期签发，
 * 进程重启必走新派发＋{@code session.hello}），其 chat_ctx 自身完好，回放伪造的上下文反而会覆盖它的真实对话记忆；
 * 但 {@code contextVersion} 回告<b>真实</b>账本版本（诚实可观测，§10.5 L609）。
 * <p>
 * <b>§6.4 L417 可恢复上下文（已实现）</b>：Python 每确认一段内容（用户最终转写／已播出的 assistant 文本／业务注入／
 * 工具请求与结果配对）即上报 {@code context.delta}，Java 经 {@link #handleContextDelta} 建账并回 {@code session.ack}；
 * 账本 {@link CustomizeContextLedger} 挂在拨号器上<b>跨 generation 存活</b>，回切时 {@link #sendResume()} 经 {@code cmd.resume}
 * <b>按序回放</b>——重派／重建分支派发的是 chat_ctx 为空的全新 agent，不回放即回切后 AI 彻底失忆
 * （§7.1 L456-457、§10.3 L584）。
 *
 * @author mr.g
 */
@Slf4j
public class CustomizeRealtimeSession implements RealtimeModelSession, WsInboundListener {

    /** 启动总期限（§6.2 L389），默认 30s。 */
    private static final long STARTUP_TIMEOUT_MS = 30_000L;
    /** 重连令牌 TTL（§6.3 L402）：覆盖本通且不超过 Asterisk 绝对时长上限，默认 7200s。 */
    private static final long RECONNECT_TTL_SECONDS = 7200L;
    /** 房间名使用独立于 sessionId 的随机标识。 */
    private static final String ROOM_PREFIX = "scr-";
    /**
     * 控制 WS 断连后的有界重连看门狗期限（ms）：略大于 Python 重连总窗口 30s（§6.3 L403），
     * 窗口内 Python 未回连即判控制通道永久丢失，释放房间令阻塞 {@code Dial} 返回、AGI 主循环收敛通话（§7.4 L488）。
     */
    private static final long RECONNECT_WATCHDOG_MS = 35_000L;
    /** 全局共享的重连看门狗调度池（任务体只释放资源、不阻塞，与 jar {@code DELAY_SCHEDULER} 同款守护池模式）。 */
    private static final java.util.concurrent.ScheduledThreadPoolExecutor WATCHDOG = watchdogExecutor();

    private static java.util.concurrent.ScheduledThreadPoolExecutor watchdogExecutor() {
        var executor = new java.util.concurrent.ScheduledThreadPoolExecutor(2,
                Thread.ofPlatform().daemon(true).name("remote-agent-reconnect-", 0).factory());
        executor.setRemoveOnCancelPolicy(true);
        return executor;
    }
    /**
     * 命令结果账本上限（条）：一通电话的命令数可远超此值，但最早的那些必然已终态且不再需要回放，
     * 故按插入序淘汰最旧即可令账本有界（与 §6.4 L413 同一原则：宁可有界也不无界持有）。
     */
    private static final int MAX_COMMAND_LEDGER = 64;

    private final RealtimeSessionConfig config;
    private final RealtimeSessionListener listener;
    private final CustomizeRoomDialer dialer;

    // 协作 bean（构造期从 adapter 取出为 final 字段，会话不重复注入）
    private final CustomizeWsBinder binder;
    private final LiveKitClient livekit;
    private final CustomizeSnapshotAssembler assembler;
    private final RealtimeNodeIdentity identity;
    /** WS 令牌签名密钥：复用部署级共享服务签名密钥（不新增 secret，§6.3 L401）。 */
    private final String secret;

    /** 逻辑会话稳定标识（跨 generation 不变）：envelope.sessionId／中继频道／dispatch metadata／目录键。 */
    private final String sessionId;
    /** 配置快照标识（每次快照变化）：下行帧 snapshotId，与 Python 关联校验。 */
    private final String snapshotId;
    /** 实际输出采样率（prepared 时回告编排层，与快照 audio.output 单一来源）。 */
    private final int outputSampleRate;

    // 启动就绪门（§6.2 step4）：connect() 只等 prepared；media_ready 不阻塞启动，改为门控系统播报
    private final CountDownLatch preparedLatch = new CountDownLatch(1);
    /** 启动期失败原因（WS 关闭／错误）：非空则 connect() 快速失败而非等满超时。 */
    private volatile String startupFailure;

    /**
     * 系统播报在 media_ready 前写入 {@link #pendingSpeaks} 缓冲，收到本代媒体就绪后统一放行。
     * {@code speakGate} 串行化「缓冲判定＋入队」与「置位＋冲刷」，杜绝 check-then-act 竞态漏播
     * （jar 控制线程发 greeting 与 WS 中继线程回调 media_ready 并发）。
     */
    private final Object speakGate = new Object();
    /** 是否已收到 media_ready（受 {@link #speakGate} 保护）。 */
    private boolean mediaReady = false;
    /** media_ready 前缓冲的系统播报帧（FIFO，冲刷保序；受 {@link #speakGate} 保护）。 */
    private final Queue<ControlMessages.Envelope> pendingSpeaks = new ConcurrentLinkedQueue<>();

    /**
     * 本地媒体代次（envelope.generation，PositiveInt ≥1）：由 jar {@code openModel} 经 {@link RealtimeSessionConfig#getGeneration()}
     * 注入并每转人工回切递增。fresh call==1、resume&gt;1；{@code cmd.resume} 的 {@code envelope.generation} 用旧代次（{@code generation-1}）
     * 以满足 Python {@code nextGeneration==envelope.generation+1} 校验（§7.3）。
     */
    private final int generation;
    /** 下行每会话单调序号（envelope.seq，PositiveInt ≥1）；每代次重置被 Python {@code max()} 容忍（§7.3）。 */
    private final AtomicLong downSeq = new AtomicLong(0);
    /** playback_gate 版本（防重放，§6.3 L399）。 */
    private final AtomicLong gateVersion = new AtomicLong(0);

    /**
     * 启动是否已就绪（{@link #connect()} 成功返回后置位）：{@link #onWsClosed} 据此区分「启动期断连→快速失败」与
     * 「就绪后断连→有界重连看门狗」。不复用 {@link #preparedLatch} 计数——复用分支（agent 仍在册）不再收 prepared，latch 永不归零。
     */
    private volatile boolean startupDone = false;
    /** 有界重连看门狗句柄（受 {@link #watchdogGate} 保护）：WS 断连武装、回连/关闭撤销、耗尽释放房间收敛通话（§7.4 L488）。 */
    private final Object watchdogGate = new Object();
    private ScheduledFuture<?> reconnectWatchdog;

    // LiveKit 资源标识（connect() 内建立成功后记录，close() 逆序清理；禁止仅按名称判断归属，§6.1 L375）
    private volatile String roomName;
    private volatile String roomSid;
    private volatile String dispatchId;
    private volatile String agentIdentity;
    private volatile String audioSocketUuid;
    private final CompletableFuture<Boolean> mediaReadySignal = new CompletableFuture<>();
    private final CompletableFuture<Boolean> transferReady = new CompletableFuture<>();
    private volatile String suspendCommandId;

    /** 已准入的在途响应目标，供 {@link #cancelResponse} 精确取消。 */
    private final AtomicReference<String> activeResponseId = new AtomicReference<>();

    /** function.call 的 callId → [utteranceId, responseId]：cmd.function_result 回填关联（bridge 再校验，§6.3 L436）。 */
    private final Map<String, String[]> callContext = new ConcurrentHashMap<>();

    /**
     * 上行消息水位（§6.3 L404）：本 epoch 内消费到的最高信封 seq，重连时经 {@code session.resync} 回告后归零。
     * Python 每连重置 {@code up_seq}，两边同阶可比，故语义是「刚结束的那个 epoch 我消费到的最高上行序号」，
     * Python 拿它与自己在该 epoch 实发数对比即可判定断连期间丢了多少上行帧。
     */
    private final AtomicLong upSeq = new AtomicLong(0);

    /**
     * 命令结果账本（commandId → 结果，§6.3 L404「命令结果」）：下发命令即登记 {@code accepted}、收到 {@code command.ack}
     * 更新为 {@code completed}/{@code failed}，重连时经 resync 回放，令 Python <b>不重播 greeting、不重跑工具</b>。
     * 插入序 + {@link #MAX_COMMAND_LEDGER} 上限淘汰最旧，保证长通话下账本有界。
     */
    private final Map<String, ControlMessages.CommandResult> commandLedger = Collections.synchronizedMap(
            new LinkedHashMap<>(32, 0.75f, false) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, ControlMessages.CommandResult> eldest) {
                    return size() > MAX_COMMAND_LEDGER;
                }
            });

    /**
     * 最近一次播放授权（§6.3 L404「播放状态」）：resync 回放令 Python 的 hold/release/discard 状态收敛。
     * {@code playbackGate} 初值为 {@code release}（无在途播放时的良性默认，与 Python 契约 Literal 一致）。
     */
    private volatile String playbackResponseId;
    private volatile String playbackGate = "release";

    private final AtomicBoolean closed = new AtomicBoolean(false);

    public CustomizeRealtimeSession(CustomizeRealtimeAdapter adapter, RealtimeSessionConfig config,
                                    RealtimeSessionListener listener, CustomizeRoomDialer dialer) {
        this.config = config;
        this.listener = listener;
        this.dialer = dialer;
        this.binder = adapter.binder();
        this.livekit = adapter.livekit();
        this.assembler = adapter.assembler();
        this.identity = adapter.identity();
        this.secret = identity.getSignatureSecret();
        this.sessionId = Fc.isNotBlank(config.getSessionId()) ? config.getSessionId() : config.getSnapshotId();
        this.snapshotId = config.getSnapshotId();
        this.outputSampleRate = assembler.outputSampleRate(config);
        // 代次由 jar openModel 注入（每转人工回切递增）：区分 fresh(==1) 与 resume(>1) 建连路径（§7）
        this.generation = Math.max(1, config.getGeneration());
    }

    // ─────────────────────────── RealtimeModelSession：启动与生命周期 ───────────────────────────

    /**
     * 建立会话（AGI 线程同步）：走到 {@code session.prepared}（或复用分支的 {@code cmd.resume}）并
     * {@link CustomizeRoomDialer#bindRoom} 公布房间名即返回，<b>不阻塞整通 Dial</b>（阻塞 Dial 在媒体策略 {@code awaitSignal}，见类 javadoc）。
     * 据 {@link #generation} 分流：fresh（==1）建房＋派发＋hello；resume（&gt;1）按房间健康探测走复用／重派／重建并下发 {@code cmd.resume}（§7）。
     * 任一步失败按已取得资源逆序清理后上抛，由 jar {@code RealtimeCallSession.openModel} 收敛；缺拨号器（未经 registry 注册）即快速失败，绝不静默跳过桥接。
     */
    @Override
    public void connect() throws Exception {
        if (dialer == null) {
            throw new IllegalStateException("customize 会话缺拨号器(sessionId=" + sessionId
                    + ")：L7 控制面须在派发前经 CustomizeRoomDialerRegistry 注册");
        }
        try {
            if (generation > 1) {
                connectResume();
            } else {
                connectFresh();
            }
            startupDone = true;
        } catch (Exception e) {
            // 任一步失败：按已取得资源逆序清理（§6.2 L389），不泄漏房间／派发／中继订阅
            closed.set(true);
            releaseResources("startup_failed");
            throw e;
        }
    }

    /** fresh call（generation==1）启动：owner 注册→CreateRoom→CreateDispatch→等 prepared→公布房间名（§6.2 step1-5）。 */
    private void connectFresh() throws Exception {
        dialer.bindSession(sessionId);
        // step2：owner 注册本地会话＋订阅 rt:{sessionId}:up（订阅先于发布，须在 createDispatch 前，§5.2 L335）
        binder.registerOwner(sessionId, this);
        // CreateRoom 成功后记录独立的房间标识。
        String name = ROOM_PREFIX + IdUtil.fastSimpleUUID();
        LiveKitClient.Room room = livekit.createRoom(name, null);
        roomName = name;
        roomSid = room.sid();
        dialer.attachRoom(roomSid, null, null);
        // step3：CreateDispatch（metadata 仅携 sessionId＋短时 bootstrap，见 createDispatchFor）
        dispatchId = createDispatchFor(roomName);
        dialer.attachRoom(roomSid, dispatchId, null);
        // 等 Python 完成控制握手并开放本代 AudioSocket 监听。
        awaitStartup(preparedLatch, "session.prepared");
        // 公布房间名。控制线程激活后，AGI 主循环执行阻塞的 AudioSocket 媒体应用。
        dialer.bindRoom(roomName);
        log.info("[Customize] 会话就绪(prepared，待媒体策略桥接): session={} room={} roomSid={} dispatch={} agent={}",
                sessionId, roomName, roomSid, dispatchId, agentIdentity);
    }

    /**
     * 转人工回切（generation&gt;1）恢复：先经 {@link CustomizeWsBinder#rebindOwnerListener} 让新代次会话接管<b>同一</b> owner 注册
     * （保留 WS 与权威 epoch，§7.3 step2），再按拨号器保留的房间上下文做应用层健康探测，选择复用／重派／重建（§7.1 L453-459）。
     * 探测或复用/重派失败时唯一兜底是新房重建（{@link #rebuild}），绝不静默失败导致 caller 接不回 AI。
     */
    private void connectResume() throws Exception {
        // owner 重绑保 epoch（保留的 WS 连接得以延续，cmd.resume 经同一 epoch 下发）；未注册则退化为重新注册（罕见，epoch 重置）
        if (!binder.rebindOwnerListener(sessionId, this)) {
            log.warn("[Customize] 恢复期 owner 未注册，退化为重新注册(epoch 重置): session={}", sessionId);
            binder.registerOwner(sessionId, this);
        }
        CustomizeRoomDialer.RoomContext ctx = dialer.roomContext();
        boolean resumed = false;
        if (dialer.hasRoom() && ctx != null && Fc.isNotBlank(ctx.roomName())) {
            try {
                if (probeRoom(ctx.roomName(), ctx.roomSid())) {
                    if (Fc.isNotBlank(ctx.agentIdentity()) && probeAgent(ctx.roomName(), ctx.agentIdentity())
                            && binder.hasActiveHolder(sessionId)) {
                        reuseRoom(ctx);   // 房间与 agent 均健康：复用（保留 agent 对话记忆）
                    } else {
                        redispatch(ctx);  // 房间健康但 agent 不可用：同房间重派新 agent
                    }
                    resumed = true;
                }
            } catch (Exception probe) {
                log.warn("[Customize] 恢复期健康探测/复用异常，转新房重建: session={} err={}", sessionId, probe.toString());
            }
        }
        if (!resumed) {
            rebuild(ctx);  // 房间不健康/超保留窗/探测失败：新房重建（清理旧房后重建，§7.1 L459）
        }
    }

    /**
     * 复用：原房间与 agent 均健康，无需重派/重建。恢复房间标识→公布房间名→下发 {@code cmd.resume}（agent 已 prepared，不再等）。
     * <p>
     * <b>不重启 Python 故本分支不收 {@code session.prepared}</b>（{@link #awaitStartup} 只用于重派/重建），
     * Python 处理 {@code cmd.resume} 后认领新 AudioSocket 连接并重报 {@code session.media_ready}。
     * {@link #handleMediaReady} 到达前 {@link #mediaReady} 为 false，§7.3 step5 的承接话术按设计缓冲在
     * {@link #pendingSpeaks}（§4 L197：首句必须 media_ready，不做超时强行播报）。
     */
    private void reuseRoom(CustomizeRoomDialer.RoomContext ctx) {
        roomName = ctx.roomName();
        roomSid = ctx.roomSid();
        audioSocketUuid = ctx.audioSocketUuid();
        dispatchId = ctx.dispatchId();
        agentIdentity = ctx.agentIdentity();
        dialer.bindRoom(roomName);
        dialer.attachRoom(roomSid, dispatchId, agentIdentity);
        sendResume();
        log.info("[Customize] 恢复-复用原房间(agent 在册): session={} gen={} room={} agent={}",
                sessionId, generation, roomName, agentIdentity);
    }

    /** 重派：原房间健康但 agent 不可用，清理旧派发后在同房间重派，等 prepared→公布房间名→{@code cmd.resume}。 */
    private void redispatch(CustomizeRoomDialer.RoomContext ctx) throws Exception {
        roomName = ctx.roomName();
        roomSid = ctx.roomSid();
        binder.closeHolder(sessionId, "agent_replaced");
        if (Fc.isNotBlank(ctx.dispatchId())) {
            try {
                livekit.deleteDispatch(roomName, ctx.dispatchId());
            } catch (RuntimeException e) {
                log.warn("[Customize] 重派清理旧 dispatch 异常(忽略): session={} dispatch={} err={}", sessionId, ctx.dispatchId(), e.toString());
            }
        }
        dispatchId = createDispatchFor(roomName);
        dialer.attachRoom(roomSid, dispatchId, null);
        awaitStartup(preparedLatch, "session.prepared");
        dialer.bindRoom(roomName);
        dialer.attachRoom(roomSid, dispatchId, agentIdentity);
        sendResume();
        log.info("[Customize] 恢复-原房间重派新 agent: session={} gen={} room={} dispatch={} agent={}",
                sessionId, generation, roomName, dispatchId, agentIdentity);
    }

    /**
     * 重建：房间不健康/超保留窗/探测失败——清理保留的旧房间（不经 {@code dialer.release}，以保 owner 注册与 sessionId），
     * 建新房＋新派发，等 prepared→公布房间名→{@code cmd.resume}（新 agent 为 fresh，resume 将其对齐到当前代次）。
     */
    private void rebuild(CustomizeRoomDialer.RoomContext ctx) throws Exception {
        binder.closeHolder(sessionId, "agent_replaced");
        if (ctx != null && Fc.isNotBlank(ctx.roomName())) {
            if (Fc.isNotBlank(ctx.dispatchId())) {
                try {
                    livekit.deleteDispatch(ctx.roomName(), ctx.dispatchId());
                } catch (RuntimeException e) {
                    log.warn("[Customize] 重建清理旧 dispatch 异常(忽略): session={} err={}", sessionId, e.toString());
                }
            }
            try {
                livekit.deleteRoom(ctx.roomName());
            } catch (RuntimeException e) {
                log.warn("[Customize] 重建清理旧房间异常(忽略): session={} room={} err={}", sessionId, ctx.roomName(), e.toString());
            }
        }
        String name = ROOM_PREFIX + IdUtil.fastSimpleUUID();
        LiveKitClient.Room room = livekit.createRoom(name, null);
        roomName = name;
        roomSid = room.sid();
        dialer.attachRoom(roomSid, null, null);
        dispatchId = createDispatchFor(roomName);
        dialer.attachRoom(roomSid, dispatchId, null);
        awaitStartup(preparedLatch, "session.prepared");
        dialer.bindRoom(roomName);
        dialer.attachRoom(roomSid, dispatchId, agentIdentity);
        sendResume();
        log.info("[Customize] 恢复-新房重建: session={} gen={} room={} dispatch={} agent={}",
                sessionId, generation, roomName, dispatchId, agentIdentity);
    }

    /** CreateDispatch（指定 worker，metadata 仅携 sessionId＋短时 bootstrap；owner/bootId 在令牌 claims 内，Python 只连单一 Nginx 代理地址，§6.2 L381／§10.1 L538）。 */
    private String createDispatchFor(String room) {
        String bootstrap = WsControlToken.signBootstrap(secret, sessionId, identity.getNodeId(),
                identity.getBootId(), WsControlToken.DEFAULT_BOOTSTRAP_TTL_SECONDS);
        String dispatchMeta = JSONUtil.createObj()
                .set("sessionId", sessionId)
                .set("bootstrapToken", bootstrap)
                .toString();
        return livekit.createDispatch(room, dispatchMeta).id();
    }

    /** 房间健康探测：ListRooms 名称匹配且 SID 匹配（SID 是权威标识，禁止仅按名称判断归属，§6.1 L375）；异常按不健康处理。 */
    private boolean probeRoom(String name, String expectedSid) {
        try {
            for (LiveKitClient.Room r : livekit.listRooms()) {
                if (name.equals(r.name())) {
                    return Fc.isBlank(expectedSid) || expectedSid.equals(r.sid());
                }
            }
            return false;
        } catch (RuntimeException e) {
            log.warn("[Customize] 探测房间健康异常(按不健康处理): room={} err={}", name, e.toString());
            return false;
        }
    }

    /** agent 健康探测：ListParticipants 查 agentIdentity 是否在册（identity 精确识别，§6.1 L375）；异常按不健康处理。 */
    private boolean probeAgent(String room, String agentId) {
        try {
            for (LiveKitClient.Participant p : livekit.listParticipants(room)) {
                if (agentId.equals(p.identity())) {
                    return true;
                }
            }
            return false;
        } catch (RuntimeException e) {
            log.warn("[Customize] 探测 agent 健康异常(按不健康处理): room={} agent={} err={}", room, agentId, e.toString());
            return false;
        }
    }

    /** 等待一个启动就绪门：超时或启动期失败均转明确异常（不等满两段超时）。 */
    private void awaitStartup(CountDownLatch latch, String what) throws InterruptedException {
        if (!latch.await(STARTUP_TIMEOUT_MS, TimeUnit.MILLISECONDS)) {
            throw new IllegalStateException("customize 启动超时：" + what + " 未抵达("
                    + STARTUP_TIMEOUT_MS + "ms), session=" + sessionId);
        }
        if (startupFailure != null) {
            throw new IllegalStateException("customize 启动失败(" + what + " 前)：" + startupFailure
                    + ", session=" + sessionId);
        }
    }

    /** 用户音频由 Python 通过 AudioSocket 直接接收。 */
    @Override
    public void appendAudio(byte[] pcm) {
        // no-op
    }

    /** 取消当前已准入的响应。未准入的候选通过 response.accepted 拒绝。 */
    @Override
    public void cancelResponse() {
        if (closed.get()) {
            return;
        }
        String responseId = activeResponseId.get();
        if (Fc.isBlank(responseId)) {
            log.debug("[Customize] 跳过 cancel_response：无在途响应目标, session={}", sessionId);
            return;
        }
        ControlMessages.CancelResponse cr = new ControlMessages.CancelResponse()
                .setCommandId(IdUtil.fastSimpleUUID())
                .setSnapshotId(snapshotId)
                .setResponseId(responseId);
        send(cr);
    }

    /** 系统原文播报（开场语／技能播报）：Java 预分配 responseId，Python 原样回呈（response.accepted 按此关联，§6.3 L397）。 */
    @Override
    public void speakText(String text) {
        speakText(text, true);
    }

    @Override
    public void speakText(String text, boolean allowInterruptions) {
        sendSpeak(ControlCodec.TYPE_SPEAK_TEXT, text, allowInterruptions);
    }

    /** 系统指令播报（静默引导／挂机结束语）：交 Python 结合上下文自由生成一轮。 */
    @Override
    public void speakInstruction(String instruction) {
        speakInstruction(instruction, true);
    }

    @Override
    public void speakInstruction(String instruction, boolean allowInterruptions) {
        sendSpeak(ControlCodec.TYPE_SPEAK_INSTRUCTION, instruction, allowInterruptions);
    }

    /** 无固定开场语时由模型主动开场（text 空串占位，Python {@code Speak.text} 必填）。 */
    @Override
    public void startConversation() {
        sendSpeak(ControlCodec.TYPE_START_CONVERSATION, "", true);
    }

    private void sendSpeak(String type, String text, boolean allowInterruptions) {
        if (closed.get()) {
            return;
        }
        ControlMessages.Speak speak = new ControlMessages.Speak()
                .setCommandId(IdUtil.fastSimpleUUID())
                .setResponseId(IdUtil.fastSimpleUUID())
                .setSnapshotId(snapshotId)
                .setSystem(true)
                .setTiming("immediate")
                .setAllowInterruptions(allowInterruptions ? null : Boolean.FALSE)
                .setText(text);
        speak.setType(type);
        // media_ready 前缓冲（caller 尚未桥进房间，空播无意义）；到达后由 handleMediaReady 统一冲刷。
        // speakGate 内完成「判定＋入队」，与置位＋冲刷互斥，杜绝 check-then-act 竞态漏播。
        synchronized (speakGate) {
            if (!mediaReady) {
                pendingSpeaks.offer(speak);
                return;
            }
        }
        send(speak);
    }

    /** 回填工具结果（同 callId 关联）：取 function.call 登记的 utteranceId/responseId（Python 二者必填非空）。 */
    @Override
    public void submitFunctionResult(String callId, String outputJson, boolean triggerResponse) {
        if (closed.get()) {
            return;
        }
        String[] ctx = (Fc.isNotBlank(callId)) ? callContext.remove(callId) : null;
        if (ctx == null) {
            // 缺关联上下文（callId 未知／已回填）：无法构造合法 function_result（utteranceId/responseId 必填），fail-safe 跳过
            log.warn("[Customize] function_result 缺关联上下文，跳过: session={} callId={}", sessionId, callId);
            return;
        }
        ControlMessages.FunctionResult fr = new ControlMessages.FunctionResult()
                .setCommandId(IdUtil.fastSimpleUUID())
                .setUtteranceId(ctx[0])
                .setResponseId(ctx[1])
                .setSnapshotId(snapshotId)
                .setCallId(callId)
                .setOutput(outputJson == null ? "" : outputJson)
                .setTriggerResponse(triggerResponse);
        send(fr);
    }

    // ─────────────────────────── turn-gating 授权下发（jar 桥接调用，MVP 硬性要求） ───────────────────────────

    /** 下发本轮用户发言授权裁决（{@code pass|claimed|holding}）；关联 ID 缺失即跳过（端对端厂商路径恒 null，不受影响）。 */
    @Override
    public void emitTurnDecision(String reqId, String utteranceId, String decision) {
        if (closed.get() || Fc.isBlank(reqId) || Fc.isBlank(utteranceId)) {
            return;
        }
        ControlMessages.TurnDecision td = new ControlMessages.TurnDecision()
                .setReqId(reqId)
                .setUtteranceId(utteranceId)
                .setSnapshotId(snapshotId)
                .setDecision(decision);
        send(td);
    }

    /** 下发正式响应准入确认（携 turnSeq／gate）；reqId/responseId 缺失即跳过（Python 二者必填非空）。 */
    @Override
    public void emitResponseAccepted(String reqId, String responseId, boolean accepted,
                                     long turnSeq, String gate, String reasonCode) {
        if (closed.get() || Fc.isBlank(reqId) || Fc.isBlank(responseId)) {
            return;
        }
        ControlMessages.ResponseAccepted ra = new ControlMessages.ResponseAccepted()
                .setReqId(reqId)
                .setResponseId(responseId)
                .setSnapshotId(snapshotId)
                .setAccepted(accepted)
                .setTurnSeq(turnSeq)
                .setGate(gate)
                .setReasonCode(reasonCode);
        // 记下这次播放授权供重连 resync 回放（§6.3 L404）；未采纳即 discard（Python 契约同此约束）。
        if (accepted) {
            activeResponseId.set(responseId);
            playbackResponseId = responseId;
            playbackGate = normalizeGate(gate);
        }
        send(ra);
    }

    /** 下发播放门控释放／丢弃（与 response.accepted 的 hold 配对，收口 KB 播放保持）；utteranceId 缺失即跳过（Python 必填非空）。 */
    @Override
    public void emitPlaybackGate(String utteranceId, String responseId, String gate) {
        if (closed.get() || Fc.isBlank(utteranceId)) {
            return;
        }
        ControlMessages.PlaybackGate pg = new ControlMessages.PlaybackGate()
                .setCommandId(IdUtil.fastSimpleUUID())
                .setSnapshotId(snapshotId)
                .setUtteranceId(utteranceId)
                .setResponseId(responseId)
                .setGateVersion(gateVersion.incrementAndGet())
                .setGate(gate);
        if (Fc.isNotBlank(responseId)) {
            // 门控推进到这一路响应：resync 回放最新授权，Python 据此收敛 hold 表（§6.3 L404）
            playbackResponseId = responseId;
            playbackGate = normalizeGate(gate);
        }
        send(pg);
    }

    @Override
    public boolean isClosed() {
        return closed.get();
    }

    /**
     * 终结会话（幂等）：撤销重连看门狗后据拨号器转接态分流——转人工暂停（{@code doTransfer→pipeline.suspend} 已置转接态）时
     * 下发 {@code cmd.suspend} 并<b>保留</b>房间/派发/owner 供回切复用（§7.2）；否则逆序清理 holder→owner（解绑中继）→dispatch→专属房间（§7.4 L487）。
     */
    @Override
    public void close() {
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        cancelReconnectWatchdog();
        mediaReadySignal.complete(false);
        if (dialer.isTransferring()) {
            log.info("[Customize] 转人工暂停，保留房间待回切复用: session={} room={} dispatch={}", sessionId, roomName, dispatchId);
            return;
        }
        releaseResources("session_terminated");
        log.info("[Customize] 会话关闭并清理资源: session={} room={} dispatch={}", sessionId, roomName, dispatchId);
    }

    /** 释放全部资源（逆序、逐项 best-effort catch 不互相阻断）；仅清理已成功创建的 LiveKit 资源。 */
    private void releaseResources(String reason) {
        if (dialer instanceof RemoteAgentContext context) {
            // 启动可能在 prepared 前失败；把已经创建的资源交给唯一所有者释放。
            if (Fc.isNotBlank(roomName)) { context.bindRoom(roomName); }
            context.attachRoom(roomSid, dispatchId, agentIdentity);
            context.releaseRemoteResources();
            return;
        }
        // 兼容只实现旧协调接口的接入；默认运行路径由 RemoteAgentContext 统一释放。
        try {
            binder.closeHolder(sessionId, reason);
        } catch (RuntimeException e) {
            log.warn("[Customize] closeHolder 异常(忽略): session={} err={}", sessionId, e.toString());
        }
        try {
            binder.unregisterOwner(sessionId);
        } catch (RuntimeException e) {
            log.warn("[Customize] unregisterOwner 异常(忽略): session={} err={}", sessionId, e.toString());
        }
        if (Fc.isNotBlank(dispatchId) && Fc.isNotBlank(roomName)) {
            try {
                livekit.deleteDispatch(roomName, dispatchId);
            } catch (RuntimeException e) {
                log.warn("[Customize] deleteDispatch 异常(忽略): session={} dispatch={} err={}", sessionId, dispatchId, e.toString());
            }
        }
        if (Fc.isNotBlank(roomName)) {
            try {
                livekit.deleteRoom(roomName);
            } catch (RuntimeException e) {
                log.warn("[Customize] deleteRoom 异常(忽略): session={} room={} err={}", sessionId, roomName, e.toString());
            }
        }
    }

    // ─────────────────────────── WsInboundListener：owner 侧控制事件 ───────────────────────────

    /** holder 绑定成功且 owner 已裁定 epoch：首绑下发权威快照 {@code session.hello}，重连下发 {@code session.resync}。 */
    @Override
    public void onWsBound(long epoch, boolean fresh) {
        if (closed.get()) {
            log.debug("[Customize] 绑定但会话已关闭，跳过下发: session={} epoch={}", sessionId, epoch);
            return;
        }
        // 回连成功（含普通重连与恢复期重绑）：撤销重连看门狗，避免误判控制通道丢失而释放房间
        cancelReconnectWatchdog();
        if (fresh) {
            // 首次绑定：下发权威快照（含模型凭证，经 WSS 保护连接，§6.3 L401）
            ControlMessages.Hello hello = new ControlMessages.Hello()
                    .setConfig(assembler.assemble(config))
                    .setReconnectToken(binder.signReconnectToken(sessionId, RECONNECT_TTL_SECONDS));
            send(hello);
            log.info("[Customize] 下发 session.hello: session={} epoch={} snapshot={}", sessionId, epoch, snapshotId);
        } else {
            // 重连：下发 resync 对齐 FSM／generation／快照／播放状态／消息水位／命令结果（§6.3 L404）。
            // upSeq 取「刚结束的 epoch 消费到的最高上行序号」并随即归零——Python 每连重置 up_seq，两边同阶可比。
            ControlMessages.Resync resync = new ControlMessages.Resync()
                    .setSnapshotId(snapshotId)
                    .setPhase(currentPhase())
                    .setUpSeq(upSeq.getAndSet(0L))
                    .setDownSeq(downSeq.get())
                    // context 诚意为空：控制 WS 重连只回到同一个 agent 进程（重连令牌按连接期签发，进程重启必走
                    // 新派发＋hello），其 chat_ctx 自身完好，回放反而会覆盖 Python 的真实对话记忆；
                    // contextVersion 则回告真实账本版本（诚实可观测，§10.5 L609）。
                    .setContextVersion(contextVersion())
                    .setContext(List.of())
                    .setCommands(commandSnapshot())
                    .setPlaybackResponseId(playbackResponseId)
                    .setPlaybackGate(playbackGate)
                    // §6.4 L411：先对账 descriptor 与收包水位，对端据此补发有界缓存中的缺块（恒非 null，否则 Python 整帧拒收）
                    .setAudioWatermarks(audioWatermarks())
                    .setReconnectToken(binder.signReconnectToken(sessionId, RECONNECT_TTL_SECONDS));
            send(resync);
            log.info("[Customize] 下发 session.resync: session={} epoch={} snapshot={} phase={} upSeq={} 命令={} 播放={}/{} 音频水位={} 上下文版本={}",
                    sessionId, epoch, snapshotId, resync.getPhase(), resync.getUpSeq(),
                    resync.getCommands().size(), resync.getPlaybackResponseId(), resync.getPlaybackGate(),
                    resync.getAudioWatermarks().size(), resync.getContextVersion());
        }
    }

    /** 收到一条已裁决、已解码的 Python 上行控制帧：按 type 分派 FSM（陈旧 epoch／解码失败已被 binder 丢弃）。 */
    @Override
    public void onControlFrame(ControlMessages.Envelope frame) {
        if (frame == null || frame.getType() == null) {
            return;
        }
        // 上行消息水位（§6.3 L404）：记本 epoch 消费到的最高信封 seq，重连时经 resync 回告 Python 供丢失判定。
        upSeq.accumulateAndGet(frame.getSeq(), Math::max);
        switch (frame.getType()) {
            case ControlCodec.TYPE_SESSION_PREPARED -> handlePrepared((ControlMessages.Prepared) frame);
            case ControlCodec.TYPE_SESSION_MEDIA_READY -> handleMediaReady((ControlMessages.MediaReady) frame);
            case ControlCodec.TYPE_USER_FINAL -> {
                ControlMessages.UserFinal uf = (ControlMessages.UserFinal) frame;
                listener.onUserFinal(uf.getReqId(), uf.getUtteranceId(), uf.getText());
            }
            case ControlCodec.TYPE_SPEECH_STARTED -> listener.onUserSpeechStarted();
            case ControlCodec.TYPE_SPEECH_STOPPED -> listener.onUserSpeechStopped();
            case ControlCodec.TYPE_RESPONSE_CREATED -> {
                ControlMessages.ResponseCreated rc = (ControlMessages.ResponseCreated) frame;
                listener.onResponseCreated(rc.getReqId(), rc.getResponseId(), rc.getUtteranceId(), rc.isSystem());
            }
            case ControlCodec.TYPE_RESPONSE_DONE -> {
                ControlMessages.ResponseEvent re = (ControlMessages.ResponseEvent) frame;
                activeResponseId.updateAndGet(active -> re.getResponseId().equals(active) ? null : active);
                clearPlayback(re.getResponseId());
                listener.onResponseDone(re.getResponseId(), !"completed".equals(re.getStatus()));
            }
            case ControlCodec.TYPE_PLAYBACK_FINISHED -> {
                String responseId = ((ControlMessages.ResponseEvent) frame).getResponseId();
                clearPlayback(responseId);
                listener.onBotAudioDone(responseId);
            }
            case ControlCodec.TYPE_BOT_TRANSCRIPT -> {
                ControlMessages.BotTranscript bt = (ControlMessages.BotTranscript) frame;
                if (bt.isFinalFlag()) {
                    listener.onBotTranscript(bt.getResponseId(), bt.getText());
                }
            }
            case ControlCodec.TYPE_FUNCTION_CALL -> handleFunctionCall((ControlMessages.FunctionCall) frame);
            // §6.4 轮次 PCM 归档：段描述符登记与收尾对账（PCM 帧本体走二进制通道 {@link #onPcmFrame}）
            case ControlCodec.TYPE_AUDIO_START -> archiveDescriptor((ControlMessages.AudioStart) frame);
            case ControlCodec.TYPE_AUDIO_END -> archiveEnd((ControlMessages.AudioEnd) frame);
            // §6.3 L404 命令结果：入账供重连 resync 回放（Python 据此不重播 greeting／不重跑工具）
            case ControlCodec.TYPE_COMMAND_ACK -> recordCommandAck((ControlMessages.CommandAck) frame);
            // §6.4 L417 可恢复上下文：Python 上报已确认条目，Java 建账并 ACK，供媒体代次重建时经 cmd.resume 回放
            case ControlCodec.TYPE_CONTEXT_DELTA -> handleContextDelta((ControlMessages.ContextDelta) frame);
            case ControlCodec.TYPE_SESSION_ERROR -> {
                String reason = ((ControlMessages.ErrorClosed) frame).getReasonCode();
                log.warn("[Customize] Python 上报 session.error: session={} reason={}", sessionId, reason);
                failStartup("session.error:" + reason);
                listener.onError(reason);
            }
            case ControlCodec.TYPE_SESSION_CLOSED -> {
                log.info("[Customize] Python 上报 session.closed: session={}", sessionId);
                failStartup("session.closed");
                listener.onClosed(1000, "session.closed");
            }
            // 播放开始等：仅观测（播放终态由 playback.finished 驱动 clearPlayback／onBotAudioDone；
            // 音频不经 JVM，PCM 归档见 audio.start/end 与 onPcmFrame；上下文见 context.delta）。
            default -> log.debug("[Customize] 观测/未处理上行帧: session={} type={}", sessionId, frame.getType());
        }
    }

    /**
     * 收到一帧上行 PCM（§6.4）：<b>仅 holder==owner 时由 binder 本地投递</b>——音频绝不进中继（§5.2 L335）。
     * 归入 {@code streamId} 对应的已登记段；无描述符的孤儿帧由汇聚点丢弃。holder≠owner 时本回调不触发，
     * {@code audio.end} 对账失败会如实标记缺口，jar 侧只留转写文本（§6.4 L414）。
     */
    @Override
    public void onPcmFrame(long streamId, long chunkSeq, byte[] pcm) {
        CustomizePcmArchive archive = archive();
        if (archive != null) {
            archive.onFrame(streamId, chunkSeq, pcm);
        }
    }

    /** 本会话的 PCM 归档汇聚点（跨 generation 存活于拨号器）；拨号器未提供则为 {@code null}（测试桩不留档）。 */
    private CustomizePcmArchive archive() {
        return (dialer != null) ? dialer.pcmArchive() : null;
    }

    /** §6.4 登记音频段描述符（段必须先声明后收帧）；无汇聚点即忽略。 */
    private void archiveDescriptor(ControlMessages.AudioStart start) {
        CustomizePcmArchive archive = archive();
        if (archive != null) {
            archive.onDescriptor(start);
        }
    }

    /** §6.4 段收尾对账（块数／字节数／摘要全符才算完整，任一不符标记缺口）；无汇聚点即忽略。 */
    private void archiveEnd(ControlMessages.AudioEnd end) {
        CustomizePcmArchive archive = archive();
        if (archive != null) {
            archive.onEnd(end);
        }
    }

    /**
     * §6.4 L411 在途音频段的收包水位（重连 resync 回告 Python 补发缺块）；无汇聚点即空表。
     * <p>
     * 补块是 <b>best-effort</b>：holder≠owner 时 PCM 从不进中继（§5.2 L335），水位恒 0 且补发亦无用，
     * 该场景由 {@code audio.end} 对账失败如实标缺口（§6.4 L414）；整通录音主档始终是 MixMonitor（§6.4 L419）。
     */
    private List<ControlMessages.AudioWatermark> audioWatermarks() {
        CustomizePcmArchive archive = archive();
        return (archive != null) ? archive.audioWatermarks() : List.of();
    }

    /**
     * 控制 WS 关闭（holder 上报）。<b>控制断连≠挂机</b>（§6.3 L402／§7.4 L488）：
     * <ul>
     *   <li>会话已终结/已转人工（{@link #closed}）：忽略——转人工期 WS 常驻，人工段收尾由 {@code media.close→dialer.release} 兜底；</li>
     *   <li>启动期（{@link #startupDone} 未置位）：视为失败快速收口，令阻塞的 {@code connect()} 立即返回而非等满超时；</li>
     *   <li>已就绪：武装有界重连看门狗——Python 在重连窗口（30s／3 次）内回连则 {@link #onWsBound} 撤销看门狗；
     *       窗口耗尽仍未回连即判控制通道永久丢失，释放房间令阻塞 {@code Dial} 返回、AGI 主循环收敛通话（§7.4 L488）。</li>
     * </ul>
     */
    @Override
    public void onWsClosed() {
        if (closed.get()) {
            log.debug("[Customize] 控制 WS 关闭但会话已终结/转人工，忽略: session={}", sessionId);
            return;
        }
        if (!startupDone) {
            log.warn("[Customize] 启动期控制 WS 关闭，快速失败: session={}", sessionId);
            failStartup("ws_closed");
            return;
        }
        log.warn("[Customize] 就绪后控制 WS 关闭，武装有界重连看门狗({}ms): session={}", RECONNECT_WATCHDOG_MS, sessionId);
        armReconnectWatchdog();
    }

    private void handlePrepared(ControlMessages.Prepared p) {
        if (closed.get() || p.getGeneration() != generation || !snapshotId.equals(p.getSnapshotId())
                || !Objects.equals(roomSid, p.getRoomSid()) || Fc.isBlank(p.getAgentIdentity())
                || Fc.isBlank(p.getAudioSocketUuid()) || p.getAudioSocketPort() < 1 || p.getAudioSocketPort() > 65535) {
            log.warn("[Customize] 忽略不匹配的 prepared: session={} generation={}", sessionId, p.getGeneration());
            return;
        }
        String host = p.getAudioSocketHost();
        if (host == null || !host.matches("[A-Za-z0-9][A-Za-z0-9.-]{0,252}") || "0.0.0.0".equals(host)) {
            log.warn("[Customize] 忽略无效的 AudioSocket 主机地址: session={}, generation={}", sessionId, generation);
            return;
        }
        try {
            audioSocketUuid = UUID.fromString(p.getAudioSocketUuid()).toString();
        } catch (IllegalArgumentException e) {
            log.warn("[Customize] 忽略非法 AudioSocket UUID: session={}", sessionId);
            return;
        }
        dialer.attachMedia(audioSocketUuid, host, p.getAudioSocketPort());
        agentIdentity = p.getAgentIdentity();
        dialer.attachRoom(roomSid, dispatchId, agentIdentity);
        // 快照生效：回告编排层实际输出采样率（与 DashScope session.updated 同语义）
        listener.onSessionConfigured(outputSampleRate);
        log.info("[Customize] session.prepared: session={} agent={} roomSid={}", sessionId, agentIdentity, roomSid);
        preparedLatch.countDown();
    }

    private void handleMediaReady(ControlMessages.MediaReady m) {
        if (closed.get() || m.getGeneration() != generation || !snapshotId.equals(m.getSnapshotId())
                || !Objects.equals(roomSid, m.getRoomSid()) || !Objects.equals(audioSocketUuid, m.getAudioSocketUuid())
                || audioSocketUuid == null) {
            log.warn("[Customize] 忽略不匹配的媒体就绪: session={} generation={}", sessionId, m.getGeneration());
            return;
        }
        int flushed = 0;
        synchronized (speakGate) {
            mediaReady = true;
            ControlMessages.Envelope pending;
            while ((pending = pendingSpeaks.poll()) != null) {
                send(pending);
                flushed++;
            }
        }
        mediaReadySignal.complete(true);
        log.info("[Customize] session.media_ready: session={} generation={} flushed={}", sessionId, generation, flushed);
    }

    private void handleFunctionCall(ControlMessages.FunctionCall fc) {
        if (!fc.getResponseId().equals(activeResponseId.get())) { return; }
        String callId = fc.getCallId();
        // 登记 callId → (utteranceId, responseId)，cmd.function_result 回填时关联（bridge 再校验 generation/snapshot，§6.3 L436）
        if (Fc.isNotBlank(callId)) {
            callContext.put(callId, new String[]{fc.getUtteranceId(), fc.getResponseId()});
        }
        FunctionCallRequest request = new FunctionCallRequest()
                .setCallId(callId)
                .setName(fc.getName())
                .setArguments(fc.getArguments() == null ? null : JSONUtil.toJsonStr(fc.getArguments()));
        log.info("[Customize] function.call: session={} name={} callId={}", sessionId, fc.getName(), callId);
        listener.onFunctionCall(request);
    }

    /** 本会话的可恢复上下文账本（跨 generation 存活于拨号器）；拨号器未提供则为 {@code null}（测试桩不建账）。 */
    private CustomizeContextLedger contextLedger() {
        return (dialer != null) ? dialer.contextLedger() : null;
    }

    /** 当前已确认上下文版本（resync 回告用）；无账本即 0。 */
    private long contextVersion() {
        CustomizeContextLedger ledger = contextLedger();
        return (ledger != null) ? ledger.version() : 0L;
    }

    /**
     * 处理 {@code context.delta}（§6.4 L417）：把 Python <b>已确认</b>的条目并入跨代次账本，并回 {@code session.ack}。
     * <ul>
     *   <li><b>快照不符即拒收</b>：人工期间配置可能已被推进，旧快照下确认的上下文对新快照不成立；</li>
     *   <li><b>版本步进违例不 ACK</b>：不确定结果不得报作成功（§10.5 L609）；</li>
     *   <li><b>无账本（测试桩）仍 ACK</b>：上报方无过错，不能因本端不建账而让它误以为通道有问题。</li>
     * </ul>
     */
    private void handleContextDelta(ControlMessages.ContextDelta delta) {
        // Python 契约保证 snapshotId 非空，故以它为左操作数即空安全（本端 snapshotId 缺失则一律拒收）
        if (delta.getSnapshotId() == null || !delta.getSnapshotId().equals(snapshotId)) {
            log.warn("[Customize] context.delta 快照不符拒收: session={} 本地={} 上报={}",
                    sessionId, snapshotId, delta.getSnapshotId());
            return;
        }
        CustomizeContextLedger ledger = contextLedger();
        if (ledger == null) {
            log.debug("[Customize] 无上下文账本(拨号器未提供)，仅 ACK: session={} version={}",
                    sessionId, delta.getContextVersion());
        } else if (!ledger.append(delta.getBaseVersion(), delta.getContextVersion(), delta.getItems())) {
            log.warn("[Customize] context.delta 版本步进违例，不 ACK: session={} base={} version={}",
                    sessionId, delta.getBaseVersion(), delta.getContextVersion());
            return;
        }
        send(new ControlMessages.SessionAck().setAckSeq(delta.getSeq()));
        log.debug("[Customize] context.delta 已入账并 ACK: session={} 条目={} version={}", sessionId,
                (delta.getItems() == null) ? 0 : delta.getItems().size(), delta.getContextVersion());
    }

    /** 启动期失败：记录原因并释放 prepared 门，使 connect() 快速失败（已就绪后为 no-op，latch 早已 countDown）。 */
    private void failStartup(String reason) {
        if (startupFailure == null) {
            startupFailure = reason;
        }
        preparedLatch.countDown();
    }

    // ─────────────────────────── 下行封装 ───────────────────────────

    /** 盖信封头（sessionId/generation/seq 单调/messageId）后经 binder 下发；epoch 由 binder 权威盖章。 */
    private boolean send(ControlMessages.Envelope frame) {
        frame.setSessionId(sessionId)
                .setGeneration(generation)
                .setSeq(downSeq.incrementAndGet())
                .setMessageId(IdUtil.fastSimpleUUID());
        registerCommand(frame);
        return binder.sendControl(sessionId, frame);
    }

    // ─────────────────────────── §6.3 L404 重连对齐：命令结果账本／播放状态／FSM 相位 ───────────────────────────

    /**
     * 把带 {@code commandId} 的下行命令登记进结果账本（初始 {@code accepted}），供重连 resync 回放（§6.3 L404）。
     * <b>单点集中在 {@link #send} 而非散到各下发处</b>：新增命令类型只要走 {@code send} 就自动入账，不会漏记。
     */
    private void registerCommand(ControlMessages.Envelope frame) {
        String commandId = switch (frame) {
            case ControlMessages.Speak m -> m.getCommandId();
            case ControlMessages.CancelResponse m -> m.getCommandId();
            case ControlMessages.FunctionResult m -> m.getCommandId();
            case ControlMessages.PlaybackGate m -> m.getCommandId();
            case ControlMessages.ConfigUpdate m -> m.getCommandId();
            case ControlMessages.SuspendClose m -> m.getCommandId();
            case ControlMessages.Resume m -> m.getCommandId();
            default -> null; // hello/resync/turn.decision/response.accepted 不是命令，无 commandId
        };
        if (Fc.isNotBlank(commandId)) {
            commandLedger.put(commandId, new ControlMessages.CommandResult()
                    .setCommandId(commandId).setStatus("accepted").setReasonCode(null));
        }
    }

    /** 命令结果账本快照（resync 回放用）：{@code synchronizedMap} 的迭代必须手动持锁，否则并发修改抛异常。 */
    private List<ControlMessages.CommandResult> commandSnapshot() {
        synchronized (commandLedger) {
            return List.copyOf(commandLedger.values());
        }
    }

    /** 命令结果入账（§6.3 L404）：只更新已登记的命令——未登记的 ack 无从关联，收下只会让账本无界增长。 */
    private void recordCommandAck(ControlMessages.CommandAck ack) {
        String commandId = ack.getCommandId();
        if (Objects.equals(suspendCommandId, commandId) && ack.getGeneration() == generation
                && "completed".equals(ack.getStatus())) {
            transferReady.complete(true);
        }
        if (Fc.isBlank(commandId) || !commandLedger.containsKey(commandId)) {
            log.debug("[Customize] 收到未登记命令的 ack，忽略: session={} commandId={}", sessionId, commandId);
            return;
        }
        commandLedger.put(commandId, new ControlMessages.CommandResult()
                .setCommandId(commandId)
                .setStatus(normalizeStatus(ack.getStatus()))
                .setReasonCode(ack.getReasonCode()));
    }

    /**
     * 播放门控归一：Python {@code playbackGate} 是 {@code Literal["hold","release","discard"]} 且 {@code extra=forbid}，
     * 非法值会令 Python <b>整帧丢弃 resync</b>（比重连不对齐更糟），故下发前必须收敛到合法枚举。
     */
    private static String normalizeGate(String gate) {
        return switch (gate == null ? "" : gate) {
            case "hold", "discard" -> gate;
            default -> "release";
        };
    }

    /** 命令结果状态归一（Python {@code Literal["accepted","completed","failed"]}，理由同 {@link #normalizeGate}）。 */
    private static String normalizeStatus(String status) {
        return switch (status == null ? "" : status) {
            case "accepted", "failed" -> status;
            default -> "completed";
        };
    }

    /**
     * 播放状态收尾（§6.3 L404）：<b>只清与自己登记的那一路匹配的</b>——迟到／乱序的旧 responseId 不得把新一轮的
     * 播放授权抹掉，否则 resync 会回放出错误的门控，Python 据此把正在 hold 的候选误放行或误丢弃。
     */
    private void clearPlayback(String responseId) {
        if (Fc.isNotBlank(responseId) && responseId.equals(playbackResponseId)) {
            playbackResponseId = null;
            playbackGate = "release";
        }
    }

    /** 当前 FSM 相位（§6.3 L404 resync 对齐项）：启动未就绪→{@code preparing}、转人工中→{@code transferring}、否则 {@code conversing}。 */
    private String currentPhase() {
        if (!startupDone) {
            return "preparing";
        }
        return dialer.isTransferring() ? "transferring" : "conversing";
    }

    // ─────────────────────────── §7 转人工：暂停／恢复下发 ───────────────────────────

    public void armMediaDeadline(Runnable onTimeout) {
        mediaReadySignal.orTimeout(generation == 1 ? 15 : 30, TimeUnit.SECONDS)
                .exceptionallyAsync(error -> { onTimeout.run(); return false; });
    }

    public void mediaClosedForTransfer() {
        transferReady.complete(true);
    }

    public boolean suspendForTransfer() throws InterruptedException {
        suspendCommandId = IdUtil.fastSimpleUUID();
        for (int attempt = 0; attempt < 2; attempt++) {
            if (transferReady.isDone()) { return true; }
            send(new ControlMessages.SuspendClose().setCommandId(suspendCommandId).setReasonCode("transfer"));
            try {
                return transferReady.get(3, TimeUnit.SECONDS);
            } catch (TimeoutException e) {
                log.warn("[Customize] 等待 AudioSocket 暂停超时: session={} attempt={}", sessionId, attempt + 1);
            } catch (ExecutionException e) {
                return false;
            }
        }
        return transferReady.isDone();
    }

    /**
     * 下发 {@code cmd.resume}（回切 AI 确认式切换，§7.3）：{@code nextGeneration==generation}（新代次），而 {@code envelope.generation}
     * 用<b>旧代次</b>（{@code generation-1}），以满足 Python {@code control_protocol} 的 {@code nextGeneration==envelope.generation+1} 校验。
     * java_channel {@code _on_text} 不比对 {@code envelope.generation} 与通道态、{@code _down_seq} 取 {@code max} 容忍每代次重置，
     * 故本帧对复用（同一 suspended agent，_generation==generation-1）、重派／重建（fresh agent，_generation==1）三分支均成立。
     * 走专用发送路径（不用 {@link #send}，后者恒盖当前代次）。
     */
    private void sendResume() {
        CustomizeContextLedger ledger = contextLedger();
        // 恒非 null：Python 侧该字段是 tuple，null 会令整帧 resume 被丢弃（新 agent 永远停在暂停态、caller 接不回 AI）
        List<ControlMessages.ContextItem> context = (ledger != null) ? ledger.snapshot() : List.of();
        long ctxVersion = (ledger != null) ? ledger.version() : 0L;
        ControlMessages.Resume resume = new ControlMessages.Resume()
                .setCommandId(IdUtil.fastSimpleUUID())
                .setNextGeneration(generation)
                .setSnapshotId(snapshotId)
                .setContextVersion(ctxVersion)
                .setContext(context);
        resume.setSessionId(sessionId)
                .setGeneration(generation - 1)
                .setSeq(downSeq.incrementAndGet())
                .setMessageId(IdUtil.fastSimpleUUID());
        registerCommand(resume); // 走专用发送路径不经 send()，故命令账本须在此显式登记
        binder.sendControl(sessionId, resume);
        // 回放的条数与版本是排查「回切后 AI 失忆」的第一手证据，故三分支共用此处统一 INFO
        log.info("[Customize] 下发 cmd.resume: session={} generation={}->{} snapshot={} 上下文={}条@v{}",
                sessionId, generation - 1, generation, snapshotId, context.size(), ctxVersion);
    }

    // ─────────────────────────── §7 有界重连看门狗（控制断连≠挂机，§7.4 L488） ───────────────────────────

    /**
     * 武装重连看门狗（就绪后 WS 断连时）：{@value #RECONNECT_WATCHDOG_MS}ms 内 Python 未回连即判控制通道永久丢失。
     * {@code watchdogGate} 内 check-then-arm，与 {@link #cancelReconnectWatchdog}/{@link #onReconnectExhausted} 互斥，杜绝重复武装或撤销竞态。
     */
    private void armReconnectWatchdog() {
        synchronized (watchdogGate) {
            if (closed.get() || reconnectWatchdog != null) {
                return;
            }
            reconnectWatchdog = WATCHDOG.schedule(this::onReconnectExhausted, RECONNECT_WATCHDOG_MS, TimeUnit.MILLISECONDS);
        }
    }

    /** 撤销重连看门狗（回连成功／会话关闭时）：取出并置空后在锁外 cancel，避免持锁调用 Future。 */
    private void cancelReconnectWatchdog() {
        ScheduledFuture<?> f;
        synchronized (watchdogGate) {
            f = reconnectWatchdog;
            reconnectWatchdog = null;
        }
        if (f != null) {
            f.cancel(false);
        }
    }

    /**
     * 重连窗口耗尽时释放房间和控制通道。Python 关闭媒体 TCP 后，AGI 从 AudioSocket 返回并收尾。以 CAS 抢占终结权，
     * 与 {@link #close()} 互斥（仅首个成功者清理）。<b>不在本后台线程回调 listener</b>（§7.4 L490：终结由 AGI 主循环驱动，避免跨线程发控制事件）。
     */
    private void onReconnectExhausted() {
        synchronized (watchdogGate) {
            reconnectWatchdog = null;
        }
        if (!closed.compareAndSet(false, true)) {
            return; // 会话已被 close()（caller 挂机/转人工）终结，无需看门狗释放
        }
        log.error("[Customize] 控制 WS 重连窗口耗尽({}ms)，释放房间收敛通话: session={} room={}", RECONNECT_WATCHDOG_MS, sessionId, roomName);
        try {
            dialer.release();
        } catch (RuntimeException e) {
            log.warn("[Customize] 看门狗释放房间异常(忽略): session={} err={}", sessionId, e.toString());
        }
    }
}
