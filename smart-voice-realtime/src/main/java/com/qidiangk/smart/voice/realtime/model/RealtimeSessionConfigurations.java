package com.qidiangk.smart.voice.realtime.model;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 统一入口的纯配置边界；不读取业务存储，不创建网络连接。 */
public final class RealtimeSessionConfigurations {
	private RealtimeSessionConfigurations() {}

	public static RealtimeSessionConfig snapshot(RealtimeSessionConfig source) {
		if (source == null) {
			throw new IllegalArgumentException("会话配置 DTO 不能为空");
		}
		json(source.getVariables(), 0);
		json(source.getTools(), 0);
		if (source.getModels() != null) {
			for (var model : source.getModels()) {
				if (model == null) {
					throw new IllegalArgumentException("模型 DTO 不能为空");
				}
				if (model.getAuthConfig() != null) {
					json(model.getAuthConfig().getCredentials(), 0);
					json(model.getAuthConfig().getOptions(), 0);
				}
				json(model.getParams(), 0);
			}
		}
		final RealtimeSessionConfig config;
		try {
			config = source.copy();
		} catch (IllegalArgumentException invalid) {
			throw new IllegalArgumentException("会话 DTO 无法快照化，请使用纯数据");
		}
		config.setSnapshotId(UUID.randomUUID().toString()).setSessionId(null).setGeneration(1);
		if (config.getExecutionMode() == null) {
			throw new IllegalArgumentException("会话 DTO 缺少执行模式");
		}
		if (config.getTenant() == null || config.getTenant().isBlank()) {
			config.setTenant("default");
		}
		if (config.getModels() == null) {
			config.setModels(List.of());
		}
		if (config.getTools() == null) {
			config.setTools(List.of());
		}
		if (config.getVariables() == null) {
			config.setVariables(Map.of());
		}
		config.setRuntimeConfig(RealtimeRuntimeConfig.resolve(config.getRuntimeConfig()));
		var slots = EnumSet.noneOf(ModelSlot.class);
		for (var model : config.getModels()) {
			if (model.getProvider() == null) {
				throw new IllegalArgumentException("模型 DTO 缺少 provider");
			}
			require(model.getModel(), "模型名称");
			if (model.getParams() == null) {
				model.setParams(Map.of());
			}
			ModelSlot slot = model.getSlot();
			if (slot == null) {
				throw new IllegalArgumentException("模型 DTO 缺少 slot");
			}
			if (!slots.add(slot)) {
				throw new IllegalArgumentException("模型槽位无效或重复");
			}
		}
		if (config.getExecutionMode() == ExecutionMode.PYTHON_AGENT) {
			if (!slots.equals(EnumSet.of(ModelSlot.ASR, ModelSlot.LLM, ModelSlot.TTS))) {
				throw new IllegalArgumentException("Python Agent 必须提供 asr/llm/tts 三个模型 DTO");
			}
			for (var model : config.getModels()) {
				require(model.getEndpoint(), "Python 模型 endpoint");
			}
		} else if (!slots.equals(EnumSet.of(ModelSlot.REALTIME))) {
			throw new IllegalArgumentException("Java 端到端模式必须提供一个 realtime 模型");
		}
		var vad = config.getRuntimeConfig().getVad();
		if (!Double.isFinite(vad.getThreshold()) || vad.getThreshold() < 0 || vad.getThreshold() > 1) {
			throw new IllegalArgumentException("VAD 阈值须在 0 到 1 之间");
		}
		if (vad.getSilenceDurationMs() <= 0) {
			throw new IllegalArgumentException("断句静音时长须为正数");
		}
		return config;
	}

	private static void require(String value, String name) {
		if (blank(value)) {
			throw new IllegalArgumentException("会话 DTO 缺少 " + name);
		}
	}

	private static boolean blank(String s) {
		return s == null || s.isBlank();
	}

	private static void json(Object value, int depth) {
		if (depth > 32) {
			throw new IllegalArgumentException("配置嵌套过深");
		}
		if (value == null || value instanceof String || value instanceof Boolean) {
			return;
		}
		if (value instanceof Number number) {
			if (!Double.isFinite(number.doubleValue())) {
				throw new IllegalArgumentException("配置数字必须有限");
			}
			return;
		}
		if (value instanceof Map<?, ?> map) {
			for (var entry : map.entrySet()) {
				if (!(entry.getKey() instanceof String)) {
					throw new IllegalArgumentException("配置键必须是字符串");
				}
				json(entry.getValue(), depth + 1);
			}
		} else if (value instanceof List<?> list) {
			for (var item : list) {
				json(item, depth + 1);
			}
		} else {
			throw new IllegalArgumentException("配置 DTO 只能包含纯数据，执行对象应通过业务扩展注入");
		}
	}
}
