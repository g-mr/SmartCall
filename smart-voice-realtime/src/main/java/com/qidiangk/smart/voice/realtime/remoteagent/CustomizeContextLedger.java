package com.qidiangk.smart.voice.realtime.remoteagent;

import com.qidiangk.smart.voice.realtime.remoteagent.protocol.ControlMessages;
import lombok.extern.slf4j.Slf4j;
import top.jpower.core.util.utils.Fc;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 保存 Agent 已确认的转写、业务注入和成对的工具调用，供转人工回切后按序回放。
 * 账本随会话上下文跨代次保留。控制连接重连时沿用 Agent 进程中的上下文，只同步账本版本。
 * 按插入顺序淘汰最旧条目。中继线程写入，AGI 线程读取，两者由同步方法串行化。
 *
 * @author mr.g
 */
@Slf4j
public final class CustomizeContextLedger {

	/** 账本条目上限（条）：超出按插入序淘汰最旧，令长通话下账本有界。 */
	private static final int MAX_ITEMS = 128;

	/**
	 * 单帧回放的字节预算：控制帧上限 1 MiB（{@code ControlCodec.MAX_CONTROL_BYTES}）的一半，
	 * 余量留给信封头、条目元数据与工具 {@code arguments}。
	 */
	private static final int MAX_REPLAY_BYTES = 512 * 1024;

	/** Python {@code ContextItem.role} 的 {@code Literal} 取值（回放前逐条校验，见 {@link #replayable}）。 */
	private static final Set<String> ROLES = Set.of("user", "assistant", "tool");

	/** Python {@code ContextItem.kind} 的 {@code Literal} 取值。 */
	private static final Set<String> KINDS = Set.of("message", "function_call", "function_result",
			"business_instruction");

	/** itemId → 条目；{@code LinkedHashMap} 保插入序（回放须<b>按序</b>），并发由方法级 {@code synchronized} 串行化。 */
	private final Map<String, ControlMessages.ContextItem> items = new LinkedHashMap<>(32, 0.75f, false) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<String, ControlMessages.ContextItem> eldest) {
			return size() > MAX_ITEMS;
		}
	};

	/** 已确认上下文版本：每接纳一批增量即推进到其 {@code contextVersion}，<b>只增不减</b>（滞后重报不回退）。 */
	private long version = 0L;

	/**
	 * 接纳一批已确认条目（幂等：同 {@code itemId} 只保留最后一次）。
	 *
	 * @param baseVersion    上报方所持基准版本
	 * @param contextVersion 本批推进到的版本，契约要求 {@code == baseVersion + 1}
	 * @param incoming       条目；{@code null} 视为空批
	 * @return 是否接纳。仅在<b>版本步进违例</b>时为 {@code false}（整帧拒收、账本不变），
	 *         调用方据此决定不回 ACK——不确定结果不得报作成功
	 */
	public synchronized boolean append(long baseVersion, long contextVersion,
			List<ControlMessages.ContextItem> incoming) {
		if (contextVersion != baseVersion + 1L) {
			// 契约违例（Python ContextDelta.version_step 同此约束）：整帧拒收，绝不静默改写版本号
			log.warn("[CtxLedger] 上下文版本步进非法，整帧拒收: base={} version={}", baseVersion, contextVersion);
			return false;
		}
		if (contextVersion <= version) {
			// 滞后／重报：按 itemId 幂等合并，版本不回退（重报不得让回放出现重复条目）
			merge(incoming);
			return true;
		}
		if (baseVersion != version) {
			// 缺口：中间有增量未达（通道拥塞／断连丢弃）。如实告警后仍按实收合并——
			// 少几条已确认内容远好于账本永久卡在此版本、此后所有上报全被拒（那等于恢复能力彻底失效）。
			log.warn("[CtxLedger] 上下文版本存在缺口，按实收合并: 本地={} base={} version={}",
					version, baseVersion, contextVersion);
		}
		merge(incoming);
		version = contextVersion;
		return true;
	}

	/** 当前已确认上下文版本（{@code cmd.resume}／{@code session.resync} 回放用）。 */
	public synchronized long version() {
		return version;
	}

	/**
	 * 按插入序的回放快照（{@code cmd.resume} 用），且<b>总字节有界</b>；无内容时为空表而非 {@code null}。
	 * <p>
	 * 从最新往旧累加估算字节，超预算即止（丢弃最旧），返回仍按插入序。目的是不让「{@value #MAX_ITEMS} 条长文本」
	 * 把 {@code cmd.resume} 撑过 1 MiB 帧限：那会让 {@code ControlCodec.encode} 抛异常、恢复命令根本发不出去，
	 * 回切失败整通被拆——少恢复几条旧上下文远好于回不了 AI。丢弃条数如实告警。
	 */
	public synchronized List<ControlMessages.ContextItem> snapshot() {
		List<ControlMessages.ContextItem> all = List.copyOf(items.values());
		int budget = MAX_REPLAY_BYTES;
		int from = all.size();
		for (int i = all.size() - 1; i >= 0; i--) {
			budget -= estimate(all.get(i));
			if (budget < 0) {
				break;
			}
			from = i;
		}
		if (from > 0) {
			log.warn("[CtxLedger] 回放快照超字节预算，丢弃最旧 {} 条: 总={} 保留={}",
					from, all.size(), all.size() - from);
		}
		return all.subList(from, all.size());
	}

	/** 条目字节估算：CJK 在 UTF-8 下最多 3 字节/字符故按 3 倍计，元数据与 {@code arguments} 取固定余量。 */
	private static int estimate(ControlMessages.ContextItem item) {
		int text = (item.getText() == null) ? 0 : item.getText().length() * 3;
		int generated = (item.getGeneratedText() == null) ? 0 : item.getGeneratedText().length() * 3;
		int args = (item.getArguments() == null) ? 0 : 512;
		return text + generated + args + 192;
	}

	private void merge(List<ControlMessages.ContextItem> incoming) {
		if (incoming == null) {
			return;
		}
		for (ControlMessages.ContextItem item : incoming) {
			if (replayable(item)) {
				items.put(item.getItemId(), item);
			}
		}
	}

	/**
	 * 回放前的<b>信任边界</b>校验：Python {@code ContextItem} 用 {@code Literal} 约束 role／kind 且带 correlation
	 * 校验器，任一不合规都会令 Python <b>整帧丢弃 {@code cmd.resume}</b>（{@code extra=forbid} 的 fail-closed 语义）。
	 * 恢复命令一丢，新 agent 永远停在暂停态、caller 接不回 AI——比少恢复几条上下文严重得多，故 Java 必须
	 * <b>只回放自己确知对端能解析的条目</b>（与 {@code normalizeGate}／{@code normalizeStatus} 同一理由）。
	 * <p>
	 * 不合规条目<b>单条</b>剔除并告警，其余照收：整批拒收会把好条目一起丢掉，反而少恢复内容。
	 */
	private static boolean replayable(ControlMessages.ContextItem item) {
		if (item == null || Fc.isBlank(item.getItemId()) || item.getText() == null
				|| !ROLES.contains(item.getRole()) || !KINDS.contains(item.getKind())) {
			log.warn("[CtxLedger] 剔除不合规上下文条目(itemId/role/kind/text 非法): itemId={}",
					(item == null) ? null : item.getItemId());
			return false;
		}
		String kind = item.getKind();
		// 以下三条逐字镜像 Python ContextItem.correlation：缺任一都会让对端整帧拒收
		if (("function_call".equals(kind) || "function_result".equals(kind)) && Fc.isBlank(item.getCallId())) {
			log.warn("[CtxLedger] 剔除缺 callId 的工具条目: itemId={} kind={}", item.getItemId(), kind);
			return false;
		}
		if ("function_call".equals(kind) && (Fc.isBlank(item.getName()) || item.getArguments() == null)) {
			log.warn("[CtxLedger] 剔除缺 name/arguments 的工具请求: itemId={}", item.getItemId());
			return false;
		}
		if ("business_instruction".equals(kind) && Fc.isBlank(item.getCommandId())) {
			log.warn("[CtxLedger] 剔除缺 commandId 的业务注入: itemId={}", item.getItemId());
			return false;
		}
		return true;
	}
}
