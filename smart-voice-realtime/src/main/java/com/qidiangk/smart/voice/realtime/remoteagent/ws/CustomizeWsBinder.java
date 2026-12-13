package com.qidiangk.smart.voice.realtime.remoteagent.ws;

import com.qidiangk.smart.voice.realtime.relay.RealtimeRelayMessage;
import com.qidiangk.smart.voice.realtime.relay.RealtimeRelayTransport;
import com.qidiangk.smart.voice.realtime.routing.RealtimeNodeIdentity;
import com.qidiangk.smart.voice.realtime.remoteagent.Hs256Jwt;
import com.qidiangk.smart.voice.realtime.remoteagent.WsControlToken;
import com.qidiangk.smart.voice.realtime.remoteagent.protocol.ControlCodec;
import com.qidiangk.smart.voice.realtime.remoteagent.protocol.ControlMessages;
import lombok.extern.slf4j.Slf4j;
import top.jpower.core.util.utils.Fc;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 在 WebSocket 接入节点和会话归属节点之间绑定并转发控制帧。
 * 接入节点先验签并订阅下行频道，再发布绑定事件。归属节点校验启动标识并裁定连接代次。
 * 转发控制帧时校验连接代次，并忽略被替换连接的延迟关闭事件。
 * PCM 仅在接入节点与归属节点相同时本地投递，跨节点只转发控制帧。
 *
 * @author mr.g
 */
@Slf4j
public class CustomizeWsBinder {

	private final RealtimeRelayTransport relay;
	private final RealtimeNodeIdentity identity;
	/** WS 令牌验签密钥：复用部署级共享服务签名密钥（不新增 secret 配置）。 */
	private final String secret;

	/** holder 侧：sessionId → 本地绑定（每会话在本节点至多一条有效控制连接）。 */
	private final Map<String, HolderBinding> holders = new ConcurrentHashMap<>();
	/** holder 侧反向索引：connId → sessionId（上行帧按连接定位会话；connId 本节点内唯一）。 */
	private final Map<String, String> connIndex = new ConcurrentHashMap<>();
	/** owner 侧：sessionId → 会话（epoch 权威状态 + 监听器）。 */
	private final Map<String, OwnerSession> owners = new ConcurrentHashMap<>();

	public CustomizeWsBinder(RealtimeRelayTransport relay, RealtimeNodeIdentity identity) {
		this.relay = relay;
		this.identity = identity;
		this.secret = identity.getSignatureSecret();
	}

	// holder 侧（Python WS 落点 X）

	/**
	 * 受理一条 Python 控制 WS 连接（L7 端点在握手后调用）。本地验签令牌→绑定中继（订阅 dn）→上报 {@code ws.bound} 供 owner 裁定 epoch。
	 * 令牌非法则关闭连接并拒绝。若本会话在本节点已有旧连接（重连落回同节点），旧连接被取代关闭。
	 *
	 * @param conn      WS 连接适配（{@link WsConnection}）
	 * @param authToken {@code Authorization} 携带的 bootstrap/reconnect 令牌（URL 不携带）
	 * @return 受理返回 sessionId；令牌非法/参数缺失返回 {@code null}（连接已关闭）
	 */
	public String acceptHolder(WsConnection conn, String authToken) {
		if (conn == null) {
			return null;
		}
		if (Fc.isBlank(authToken)) {
			log.warn("[WsBinder] holder 握手缺令牌，拒绝: conn={}", conn.id());
			closeQuietly(conn, "missing_token");
			return null;
		}
		WsControlToken.Claims claims;
		try {
			claims = WsControlToken.verify(secret, authToken);
		} catch (RuntimeException e) {
			// 信任边界 fail-closed：任何验签/解析异常一律拒绝，仅记错误码不回显令牌内容
			log.warn("[WsBinder] holder 令牌验签失败，拒绝: conn={} err={}", conn.id(), e.getMessage());
			closeQuietly(conn, "token_rejected");
			return null;
		}
		String sessionId = claims.sessionId();
		boolean fresh = claims.isBootstrap();
		long proposedEpoch = fresh ? 0L : claims.epoch(); // 临时 epoch，待 owner ws.bind 采纳权威值

		HolderBinding binding = new HolderBinding(conn, sessionId, claims.owner(), claims.bootId());
		binding.epoch = proposedEpoch;
		HolderBinding prev = holders.put(sessionId, binding);
		connIndex.put(conn.id(), sessionId);
		if (prev != null && prev.conn != conn) { // 重连落回同节点：取代旧连接（不 unbind，随后 bindHolder 覆盖订阅）
			connIndex.remove(prev.conn.id());
			closeQuietly(prev.conn, "superseded");
		}
		// 订阅先于发布：bindHolder 同步订阅 dn 后再发 ws.bound，避免漏收 owner 下行
		relay.bindHolder(sessionId, proposedEpoch, this::onHolderDown, null);
		relay.publishUp(sessionId, proposedEpoch,
				WsSignal.bound(sessionId, claims.bootId(), identity.getNodeId(), conn.id(), proposedEpoch, fresh)
						.encode());
		log.info("[WsBinder] holder 受理并上报 ws.bound: session={} conn={} fresh={} proposedEpoch={}",
				sessionId, conn.id(), fresh, proposedEpoch);
		return sessionId;
	}

	/**
	 * Python 上行文本帧（L7 端点回调）。<b>拒绝 Python 伪造 {@code ws.*} 内部信令</b>（防伪造绑定/裁决，信任边界），
	 * 其余上行控制帧以绑定 epoch 经中继转 owner。
	 */
	public void onHolderText(WsConnection conn, String json) {
		HolderBinding binding = holderByConn(conn);
		if (binding == null) {
			log.warn("[WsBinder] holder 收到未绑定/已取代连接的上行帧，忽略: conn={}", conn != null ? conn.id() : "null");
			return;
		}
		String type = WsSignal.typeOf(json);
		if (WsSignal.isSignalType(type)) {
			log.warn("[WsBinder] 拒绝 Python 伪造内部信令: session={} conn={} type={}", binding.sessionId, conn.id(), type);
			return;
		}
		relay.publishUp(binding.sessionId, binding.epoch, json);
	}

	/**
	 * Python 上行<b>二进制帧</b>（PCM）：<b>仅 holder==owner（X==Z）时本地投递</b>给会话归档，
	 * <b>绝不进中继</b>——中继是至多一次投递，对音频不可恢复（「音频不经此路」）。跨节点时直接丢弃：
	 * 描述符（文本帧）仍经中继到达 owner，其 {@code audio.end} 字节对账必然失败并如实标记缺口，绝不伪造 PCM。
	 * 帧头非法即丢弃且<b>不关闭连接</b>：归档数据受损不得中断控制面通话。
	 */
	public void onHolderBinary(WsConnection conn, byte[] frame) {
		HolderBinding binding = holderByConn(conn);
		if (binding == null) {
			return; // 未受理/已取代连接：无归属会话，音频帧丢弃
		}
		if (!identity.isSelf(binding.owner, binding.ownerBootId)) {
			log.debug("[WsBinder] holder≠owner，丢弃 PCM 帧(音频不入中继): session={} conn={} bytes={}",
					binding.sessionId, conn.id(), (frame != null) ? frame.length : 0);
			return;
		}
		OwnerSession session = owners.get(binding.sessionId);
		if (session == null) {
			return; // owner 已注销（会话终结）：无归档可写
		}
		if (session.currentEpoch != binding.epoch) {
			// 纵深防御：epoch 未被裁定（ws.bind 未回）或已被新连接取代的陈旧 holder 不得写入当前归档
			log.debug("[WsBinder] holder epoch 未裁定/已被取代，丢弃 PCM 帧: session={} bindEpoch={} currentEpoch={}",
					binding.sessionId, binding.epoch, session.currentEpoch);
			return;
		}
		ControlCodec.PcmFrame pcm;
		try {
			pcm = ControlCodec.decodePcmFrame(frame);
		} catch (RuntimeException e) {
			// 信任边界 fail-closed：只记错误码不回显帧内容，且绝不因归档帧非法而关掉整通控制面
			log.warn("[WsBinder] PCM 帧头非法丢弃(不关连接): session={} code={}", binding.sessionId, e.getMessage());
			return;
		}
		session.listener.onPcmFrame(pcm.streamId(), pcm.chunkSeq(), pcm.pcm());
	}

	/**
	 * 关闭控制连接时上报 {@code ws.close}，由 owner 决定重连或收尾。
	 * 清理本地绑定。跨节点时解绑本节点的中继，同节点时保留 owner 的订阅。
	 */
	public void onHolderClose(WsConnection conn) {
		if (conn == null) {
			return;
		}
		String sessionId = connIndex.get(conn.id());
		if (sessionId == null) {
			return; // 未受理或已清理
		}
		HolderBinding binding = holders.get(sessionId);
		if (binding == null || binding.conn != conn) { // 已取代的旧连接关闭：仅清索引，不动当前绑定
			connIndex.remove(conn.id());
			return;
		}
		long epoch = binding.epoch;
		String owner = binding.owner;
		String ownerBootId = binding.ownerBootId;
		holders.remove(sessionId);
		connIndex.remove(conn.id());
		// 携 holderNode／connId：owner 据此判定是否为当前有效连接，作废被取代 holder 的延迟关闭事件
		relay.publishUp(sessionId, epoch,
				WsSignal.closed(sessionId, identity.getNodeId(), conn.id(), "python_ws_closed").encode());
		if (!identity.isSelf(owner, ownerBootId)) { // 跨节点：解绑本节点中继避免订阅泄漏（X==Z 时 owner 生命周期统管）
			relay.unbind(sessionId);
		}
		log.info("[WsBinder] holder 连接关闭并上报 ws.close: session={} conn={}", sessionId, conn.id());
	}

	/** holder 收到 owner 下行（中继 dn）：内部信令本地消费，控制帧校验 epoch 后转 Python。 */
	private void onHolderDown(RealtimeRelayMessage msg) {
		String sessionId = msg.getSessionId();
		HolderBinding binding = holders.get(sessionId);
		if (binding == null) {
			return; // 已解绑/已取代
		}
		String payload = msg.getPayload();
		String type = WsSignal.typeOf(payload);
		if (WsSignal.TYPE_BIND.equals(type)) {
			WsSignal sig = WsSignal.parse(payload);
			if (sig == null) {
				return;
			}
			if (!binding.conn.id().equals(sig.getConnId())) { // dn 是广播频道：非本连接的 ws.bind → 自知被取代而关闭
				log.info("[WsBinder] holder 收到他连接 ws.bind，关闭被取代连接: session={} conn={}", sessionId, binding.conn.id());
				releaseHolder(sessionId, binding, "superseded");
				return;
			}
			if (WsSignal.STATUS_REJECTED.equals(sig.getStatus())) {
				log.warn("[WsBinder] owner 拒绝绑定，关闭连接: session={} conn={} reason={}", sessionId, binding.conn.id(),
						sig.getReason());
				releaseHolder(sessionId, binding, "rejected");
				return;
			}
			binding.epoch = sig.getEpoch(); // accepted：采纳 owner 裁定的权威 epoch
			log.info("[WsBinder] holder 采纳权威 epoch: session={} conn={} epoch={}", sessionId, binding.conn.id(),
					binding.epoch);
			return;
		}
		if (WsSignal.TYPE_CLOSE.equals(type)) {
			if (msg.getEpoch() != binding.epoch) {
				return; // 保留已经接管的连接，忽略发给旧连接的关闭信号
			}
			WsSignal sig = WsSignal.parse(payload);
			String reason = (sig != null && Fc.isNotBlank(sig.getReason())) ? sig.getReason() : "owner_close";
			log.info("[WsBinder] owner 下发 ws.close，holder 关闭并解绑: session={} conn={}", sessionId, binding.conn.id());
			releaseHolder(sessionId, binding, reason);
			return;
		}
		if (WsSignal.isSignalType(type)) { // 非预期内部信令（如 ws.bound 不应下行）：忽略，绝不转发 Python
			log.warn("[WsBinder] holder 忽略非预期内部信令: session={} type={}", sessionId, type);
			return;
		}
		if (msg.getEpoch() != binding.epoch) { // 陈旧/被取代 holder 收到超新 epoch 下行 → 自关
			log.warn("[WsBinder] holder 下行 epoch 不符，关闭被取代连接: session={} conn={} msgEpoch={} bindEpoch={}",
					sessionId, binding.conn.id(), msg.getEpoch(), binding.epoch);
			releaseHolder(sessionId, binding, "epoch_superseded");
			return;
		}
		if (binding.conn.isOpen()) { // 控制帧转发 Python（下行只控制帧，音频不经 JVM）
			binding.conn.sendText(payload);
		}
	}

	// owner 侧（AGI 落点 Z，epoch 权威）

	/**
	 * owner 注册会话（L6 派发时）：绑定上行中继，等待 holder 的 {@code ws.bound} 裁定 epoch。{@code currentEpoch} 从 0 起，首绑裁定为 1。
	 *
	 * @param sessionId 逻辑会话 ID
	 * @param listener  控制事件监听器（L6 {@code CustomizeRealtimeSession} 实现）
	 */
	public void registerOwner(String sessionId, WsInboundListener listener) {
		if (Fc.isBlank(sessionId) || listener == null) {
			log.warn("[WsBinder] owner 注册参数非法，忽略: session={}", sessionId);
			return;
		}
		OwnerSession session = new OwnerSession(sessionId, identity.getBootId(), listener);
		owners.put(sessionId, session);
		relay.bindOwner(sessionId, 0L, this::onOwnerUp, null); // 订阅先于发布（epoch 未裁定，仅记 handler）
		log.info("[WsBinder] owner 注册会话并订阅上行: session={}", sessionId);
	}

	/**
	 * owner 侧重绑控制事件监听器：转人工回切时会话按代次重建，新代次 {@code CustomizeRealtimeSession}
	 * 经本方法接管<b>同一</b> owner 注册——<b>只换 listener，不重置 {@code currentEpoch}、不重订阅中继</b>，
	 * 从而保留的 WS 连接与权威 epoch 得以延续，恢复期 {@code cmd.resume} 经同一 epoch 下发（普通重连才递增 epoch）。
	 *
	 * @return 已注册并完成重绑返回 {@code true}；会话未注册（如保留窗口内 owner 已注销）返回 {@code false}，调用方退化为 {@link #registerOwner}。
	 */
	public boolean rebindOwnerListener(String sessionId, WsInboundListener listener) {
		if (Fc.isBlank(sessionId) || listener == null) {
			return false;
		}
		OwnerSession session = owners.get(sessionId);
		if (session == null) {
			return false;
		}
		session.listener = listener;
		log.info("[WsBinder] owner 重绑监听器(保留 epoch，不重订阅): session={} epoch={}", sessionId, session.currentEpoch);
		return true;
	}

	/**
	 * owner 注销会话（通话收尾/终结）：解绑中继（移除 holder+owner 两角色）、移除会话状态。幂等。
	 * 这是中继生命周期的<b>唯一收口</b>——holder 侧关闭不解绑（X==Z 保护）。
	 */
	public void unregisterOwner(String sessionId) {
		if (Fc.isBlank(sessionId)) {
			return;
		}
		OwnerSession session = owners.remove(sessionId);
		relay.unbind(sessionId);
		if (session != null) {
			log.info("[WsBinder] owner 注销会话并解绑中继: session={}", sessionId);
		}
	}

	/**
	 * owner 以权威 epoch 盖章下发一条控制帧给 Python（经中继到 holder 转 WS）。会话未注册返回 {@code false}。
	 * 调用方（L6）负责构造消息类型/业务字段，<b>epoch 由 binder 权威覆盖</b>，无需感知。
	 */
	public boolean sendControl(String sessionId, ControlMessages.Envelope frame) {
		OwnerSession session = owners.get(sessionId);
		if (session == null || frame == null) {
			log.warn("[WsBinder] owner 下发但会话未注册/帧为空: session={}", sessionId);
			return false;
		}
		long epoch = session.currentEpoch;
		frame.setEpoch(epoch); // 权威 epoch 盖章（陈旧 holder 自会因 epoch 不符关闭）
		relay.publishDn(sessionId, epoch, ControlCodec.encode(frame));
		return true;
	}

	/**
	 * owner 主动关闭 holder 上的 Python 连接（会话终结/超时）：下发 {@code ws.close}。不注销 owner 会话（生命周期见 {@link #unregisterOwner}）。
	 */
	public void closeHolder(String sessionId, String reason) {
		OwnerSession session = owners.get(sessionId);
		long epoch = (session != null) ? session.currentEpoch : 0L;
		relay.publishDn(sessionId, epoch,
				WsSignal.close(sessionId, Fc.isNotBlank(reason) ? reason : "owner_close").encode());
		log.info("[WsBinder] owner 下发 ws.close 关闭 holder 连接: session={} epoch={}", sessionId, epoch);
	}

	/** owner 侧当前权威 epoch（供 L6 构造 reconnect 令牌/resync 对齐）；未注册返回 0。 */
	public long currentEpoch(String sessionId) {
		OwnerSession s = owners.get(sessionId);
		return (s != null) ? s.currentEpoch : 0L;
	}

	public boolean hasActiveHolder(String sessionId) {
		OwnerSession session = owners.get(sessionId);
		return session != null && session.currentConnId != null;
	}

	/** owner 签发 reconnect 令牌（携当前权威 epoch，供 hello/resync 下发；Python 只回呈不自签）。 */
	public String signReconnectToken(String sessionId, long ttlSeconds) {
		return WsControlToken.signReconnect(secret, sessionId, identity.getNodeId(), identity.getBootId(),
				currentEpoch(sessionId), ttlSeconds);
	}

	/** owner 收到 holder 上行（中继 up）：内部信令裁决，控制帧校验 epoch 后解码投递监听器。 */
	private void onOwnerUp(RealtimeRelayMessage msg) {
		String sessionId = msg.getSessionId();
		OwnerSession session = owners.get(sessionId);
		if (session == null) {
			return; // 会话已注销
		}
		String payload = msg.getPayload();
		String type = WsSignal.typeOf(payload);
		if (WsSignal.TYPE_BOUND.equals(type)) {
			WsSignal sig = WsSignal.parse(payload);
			if (sig != null) {
				adjudicateBinding(session, sig);
			}
			return;
		}
		if (WsSignal.TYPE_CLOSE.equals(type)) {
			WsSignal sig = WsSignal.parse(payload);
			WsInboundListener listener;
			synchronized (session) {
				if (isStaleClose(session, sig)) {
					log.info(
							"[WsBinder] owner 忽略被取代 holder 的延迟 ws.close（新连接已生效）: session={} closeConn={} currentConn={}",
							sessionId, sig.getConnId(), session.currentConnId);
					return;
				}
				session.currentConnId = null;
				session.currentHolderNode = null;
				listener = session.listener;
			}
			log.info("[WsBinder] owner 收到 ws.close，通知会话: session={}", sessionId);
			listener.onWsClosed();
			return;
		}
		if (WsSignal.isSignalType(type)) { // ws.bind 不应上行；忽略
			log.warn("[WsBinder] owner 忽略非预期内部信令: session={} type={}", sessionId, type);
			return;
		}
		if (msg.getEpoch() != session.currentEpoch) { // epoch 裁决：只认最新，拒绝陈旧 holder 上行
			log.warn("[WsBinder] owner 拒绝陈旧 epoch 上行帧: session={} msgEpoch={} currentEpoch={}",
					sessionId, msg.getEpoch(), session.currentEpoch);
			return;
		}
		ControlMessages.Envelope frame;
		try {
			frame = ControlCodec.decode(payload);
		} catch (ControlCodec.DecodeException e) {
			log.warn("[WsBinder] owner 上行控制帧解码失败丢弃(fail-closed): session={} code={}", sessionId, e.getMessage());
			return;
		}
		session.listener.onControlFrame(frame);
	}

	/**
	 * 裁决一次 holder 绑定：校验令牌内 bootId==本进程（拒绝前代 owner 重启前签发的陈旧令牌），严格递增 epoch（首绑=1），
	 * 按 connId 精确寻址回 {@code ws.bind}（新 holder 采纳，其余被取代 holder 自关），再回调 {@link WsInboundListener#onWsBound}。
	 * <b>先下发 ws.bind 再回调</b>：确保 X==Z 短路时 holder 已采纳新 epoch，随后的 hello/resync 下行 epoch 才相符。
	 */
	private void adjudicateBinding(OwnerSession session, WsSignal bound) {
		String sessionId = session.sessionId;
		long newEpoch;
		boolean fresh;
		synchronized (session) { // 每会话串行裁决，防并发 ws.bound 争用 epoch
			if (!session.ownerBootId.equals(bound.getBootId())) {
				log.warn("[WsBinder] owner 拒绝非本进程签发的绑定: session={} tokenBootId={} ownerBootId={}",
						sessionId, bound.getBootId(), session.ownerBootId);
				relay.publishDn(sessionId, session.currentEpoch, WsSignal.bind(sessionId, bound.getConnId(),
						session.currentEpoch, WsSignal.STATUS_REJECTED, "stale_owner").encode());
				return;
			}
			newEpoch = session.currentEpoch + 1; // owner 是唯一权威：忽略令牌 proposedEpoch，严格递增
			session.currentEpoch = newEpoch;
			// 记账当前有效连接（holderNode＋connId 成对，connId 仅节点内唯一）：供作废被取代 holder 的延迟 ws.close
			session.currentHolderNode = bound.getHolderNode();
			session.currentConnId = bound.getConnId();
			fresh = Boolean.TRUE.equals(bound.getFresh());
			relay.publishDn(sessionId, newEpoch, WsSignal.bind(sessionId, bound.getConnId(), newEpoch,
					WsSignal.STATUS_ACCEPTED, null).encode());
		}
		log.info("[WsBinder] owner 裁定绑定: session={} holder={} conn={} epoch={} fresh={}",
				sessionId, bound.getHolderNode(), bound.getConnId(), newEpoch, fresh);
		session.listener.onWsBound(newEpoch, fresh);
	}

	/**
	 * 按连接标识识别延迟到达的关闭事件，避免新连接就绪后再次启动重连看门狗。
	 * 只有事件携带连接标识且与当前连接不符时，才视为旧事件。
	 */
	private static boolean isStaleClose(OwnerSession session, WsSignal sig) {
		if (sig == null || Fc.isBlank(sig.getConnId()) || session.currentConnId == null) {
			return false;
		}
		return !session.currentConnId.equals(sig.getConnId())
				|| !Objects.equals(session.currentHolderNode, sig.getHolderNode());
	}

	// holder 侧内部工具

	/** 按连接定位当前有效绑定；连接未受理或已被取代（binding.conn != conn）返回 {@code null}。 */
	private HolderBinding holderByConn(WsConnection conn) {
		if (conn == null) {
			return null;
		}
		String sessionId = connIndex.get(conn.id());
		if (sessionId == null) {
			return null;
		}
		HolderBinding binding = holders.get(sessionId);
		return (binding != null && binding.conn == conn) ? binding : null;
	}

	/** 终结一条 holder 绑定：移除映射、关连接；跨节点解绑本节点中继，X==Z 不解绑（owner 角色仍存，生命周期由 owner 收口）。 */
	private void releaseHolder(String sessionId, HolderBinding binding, String reason) {
		HolderBinding cur = holders.get(sessionId);
		if (cur == binding) {
			holders.remove(sessionId);
		}
		connIndex.remove(binding.conn.id());
		closeQuietly(binding.conn, reason);
		if (!identity.isSelf(binding.owner, binding.ownerBootId)) {
			relay.unbind(sessionId);
		}
	}

	private static void closeQuietly(WsConnection conn, String reason) {
		try {
			if (conn.isOpen()) {
				conn.close(reason);
			}
		} catch (RuntimeException e) {
			log.warn("[WsBinder] 关闭连接异常(忽略): conn={} err={}", conn.id(), e.toString());
		}
	}

	/** holder 侧一条 Python 连接的绑定状态。 */
	private static final class HolderBinding {
		private final WsConnection conn;
		private final String sessionId;
		private final String owner; // 令牌内 owner nodeId（判 X==Z）
		private final String ownerBootId; // 令牌内 owner bootId（判 X==Z）
		private volatile long epoch; // 采纳的权威 epoch（ws.bind 前为 proposedEpoch）

		HolderBinding(WsConnection conn, String sessionId, String owner, String ownerBootId) {
			this.conn = conn;
			this.sessionId = sessionId;
			this.owner = owner;
			this.ownerBootId = ownerBootId;
		}
	}

	/** owner 侧一个会话的 epoch 权威状态与监听器。 */
	private static final class OwnerSession {
		private final String sessionId;
		private final String ownerBootId; // 本进程 bootId（校验令牌归属）
		/**
		 * 控制事件监听器（{@code CustomizeRealtimeSession}）。<b>非 final</b>：转人工回切时会话按代次重建，
		 * 新代次会话经 {@link #rebindOwnerListener} 接管同一 owner 注册而<b>不重置 epoch</b>；
		 * volatile 保证重绑（AGI 线程）对中继回调线程（{@link #onOwnerUp}）立即可见。
		 */
		private volatile WsInboundListener listener;
		private volatile long currentEpoch; // 权威 epoch，从 0 起，首绑=1，重连严格递增
		/** 当前已裁定连接的 holder 节点／连接标识（成对比较：connId 仅节点内唯一），用于作废被取代 holder 的延迟 {@code ws.close}。 */
		private volatile String currentHolderNode;
		private volatile String currentConnId;

		OwnerSession(String sessionId, String ownerBootId, WsInboundListener listener) {
			this.sessionId = sessionId;
			this.ownerBootId = ownerBootId;
			this.listener = listener;
		}
	}
}
