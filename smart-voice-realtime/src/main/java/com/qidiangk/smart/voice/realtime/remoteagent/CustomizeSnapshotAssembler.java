package com.qidiangk.smart.voice.realtime.remoteagent;

import com.qidiangk.smart.voice.realtime.remoteagent.protocol.SessionSnapshot;
import com.qidiangk.smart.voice.realtime.remoteagent.protocol.SessionSnapshot.AudioConfig;
import com.qidiangk.smart.voice.realtime.remoteagent.protocol.SessionSnapshot.AudioFormat;
import com.qidiangk.smart.voice.realtime.remoteagent.protocol.SessionSnapshot.FunctionDefinition;
import com.qidiangk.smart.voice.realtime.remoteagent.protocol.SessionSnapshot.ModelConfig;
import com.qidiangk.smart.voice.realtime.model.ExecutionMode;
import com.qidiangk.smart.voice.realtime.model.BoundModel;
import com.qidiangk.smart.voice.realtime.model.ModelAuthType;
import com.qidiangk.smart.voice.realtime.model.ModelSlot;
import com.qidiangk.smart.voice.realtime.model.RealtimeModelAdapter;
import com.qidiangk.smart.voice.realtime.model.RealtimeSessionConfig;
import top.jpower.core.util.utils.Fc;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 将本通电话的三槽绑定与运行配置装配为 Python session.hello 快照。
 *
 * @author mr.g
 */
public class CustomizeSnapshotAssembler {

	/** 电话侧输入采样率恒为 8000（{@code AudioConfig.phone_input} 强制）。 */
	public static final int INPUT_SAMPLE_RATE = 8000;
	/** 电话 PCM 边界双向固定 8k；模型接口采样率由绑定 params.sample_rate 独立提供。 */
	public static final int DEFAULT_OUTPUT_SAMPLE_RATE = 8000;

	/** 输出采样率（快照 {@code audio.output} 与适配器 {@code getOutputSampleRate} 的单一来源）。 */
	public int outputSampleRate(RealtimeSessionConfig config) {
		return DEFAULT_OUTPUT_SAMPLE_RATE;
	}

	/** 装配 customize 会话快照。 */
	public SessionSnapshot assemble(RealtimeSessionConfig config) {
		if (config.getExecutionMode() != ExecutionMode.PYTHON_AGENT) {
			throw new IllegalStateException("快照装配仅用于 Python Agent");
		}
		BoundModel asr = requireSlot(config, ModelSlot.ASR);
		BoundModel llm = requireSlot(config, ModelSlot.LLM);
		BoundModel tts = requireSlot(config, ModelSlot.TTS);

		return new SessionSnapshot()
				.setSchemaVersion(1)
				.setSnapshotId(config.getSnapshotId())
				.setProvider(RealtimeModelAdapter.PYTHON_AGENT_PROVIDER)
				.setInstructions(nz(config.getInstructions()))
				.setGreeting(nz(config.getGreeting()))
				.setResumeAnsweredText(nz(config.getResumeAnsweredFallback()))
				.setResumeUnansweredText(nz(config.getResumeUnansweredFallback()))
				.setRuntime(config.getRuntimeConfig())
				.setAudio(new AudioConfig()
						.setInput(new AudioFormat().setSampleRate(INPUT_SAMPLE_RATE))
						.setOutput(new AudioFormat().setSampleRate(outputSampleRate(config))))
				.setRealtime(null)
				.setStt(toModelConfig(asr))
				.setLlm(toModelConfig(llm))
				.setTts(toModelConfig(tts))
				.setTools(toTools(config.getTools()))
				.setToolChoice("auto");
	}

	// 模型槽

	private ModelConfig toModelConfig(BoundModel bm) {
		Map<String, Object> params = bm.getParams() == null
				? new LinkedHashMap<>()
				: new LinkedHashMap<>(bm.getParams());
		return new ModelConfig()
				.setProvider(bm.getProvider().getKey())
				.setAdapter(bm.getAdapter() == null ? null : bm.getAdapter().getCode())
				.setModel(bm.getModel())
				.setEndpoint(bm.getEndpoint())
				.setAuth(buildAuth(bm))
				.setParams(params)
				.setVoice(bm.getVoice());
	}

	/**
	 * 按 {@link BoundModel#getAuthType()} 构造 session_contract 的判别式 auth 联合（键名逐一对齐 Auth 子模型）。
	 * 凭证仅在此内存装配、经 WSS 下发 Python，禁止入日志（{@code BoundModel} 已将其排除出 toString）。
	 */
	private Map<String, Object> buildAuth(BoundModel bm) {
		ModelAuthType type = bm.getAuthType() == null ? ModelAuthType.API_KEY : bm.getAuthType();
		if (type == ModelAuthType.NONE) {
			return Map.of("type", type.getCode());
		}
		Map<String, Object> auth = bm.getAuthConfig() == null ? new LinkedHashMap<>() : bm.getAuthConfig().toMap();
		auth.put("type", type.getCode());
		return auth;
	}

	private List<FunctionDefinition> toTools(List<Map<String, Object>> tools) {
		List<FunctionDefinition> out = new ArrayList<>();
		if (Fc.isEmpty(tools)) {
			return out;
		}
		for (Map<String, Object> t : tools) {
			out.add(new FunctionDefinition()
					.setType(asString(t.get("type")) == null ? "function" : asString(t.get("type")))
					.setName(asString(t.get("name")))
					.setDescription(asString(t.get("description")))
					.setParameters(asMap(t.get("parameters"))));
		}
		return out;
	}

	// 工具方法

	private static BoundModel requireSlot(RealtimeSessionConfig config, ModelSlot slot) {
		BoundModel bm = config.boundModel(slot);
		if (bm == null) {
			throw new IllegalStateException("customize 缺少模型槽: " + slot.getSlot());
		}
		return bm;
	}

	private static String nz(String s) {
		return s == null ? "" : s;
	}

	private static String asString(Object v) {
		return (v instanceof String s) ? s : null;
	}

	@SuppressWarnings("unchecked")
	private static Map<String, Object> asMap(Object v) {
		return (v instanceof Map) ? (Map<String, Object>) v : new LinkedHashMap<>();
	}
}
