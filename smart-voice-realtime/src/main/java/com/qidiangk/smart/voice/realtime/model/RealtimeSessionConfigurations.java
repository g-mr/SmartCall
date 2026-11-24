package com.qidiangk.smart.voice.realtime.model;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 统一入口的纯配置边界；不读取业务存储，不创建网络连接。 */
public final class RealtimeSessionConfigurations {
    private RealtimeSessionConfigurations() { }

    public static RealtimeSessionConfig snapshot(RealtimeSessionConfig source) {
        if (source == null) { throw new IllegalArgumentException("会话配置 DTO 不能为空"); }
        json(source.getVariables(), 0);
        json(source.getModelParams(), 0);
        json(source.getRuntimeConfig(), 0);
        json(source.getTools(), 0);
        if (source.getModels() != null) {
            for (var model : source.getModels()) {
                if (model == null) { throw new IllegalArgumentException("模型 DTO 不能为空"); }
                if (model.getAuthConfig() != null) {
                    json(model.getAuthConfig().getCredentials(), 0);
                    json(model.getAuthConfig().getOptions(), 0);
                }
                json(model.getParams(), 0);
            }
        }
        final RealtimeSessionConfig config;
        try { config = source.copy(); }
        catch (IllegalArgumentException invalid) { throw new IllegalArgumentException("会话 DTO 无法快照化，请使用纯数据"); }
        config.setSnapshotId(UUID.randomUUID().toString()).setSessionId(null).setGeneration(1);
        config.setExecutionMode(source.effectiveExecutionMode());
        if (config.getTenant() == null || config.getTenant().isBlank()) { config.setTenant("default"); }
        if (config.getModels() == null) { config.setModels(List.of()); }
        if (config.getTools() == null) { config.setTools(List.of()); }
        if (config.getVariables() == null) { config.setVariables(Map.of()); }
        if (config.getModelParams() == null) { config.setModelParams(Map.of()); }
        if (config.getRuntimeConfig() == null) { config.setRuntimeConfig(Map.of()); }
        applyRuntime(config);
        var slots = EnumSet.noneOf(ModelSlot.class);
        for (var model : config.getModels()) {
            ModelSlot slot = model.getSlot();
            if (slot == null) { throw new IllegalArgumentException("模型 DTO 缺少 slot"); }
            if (!slots.add(slot)) {
                throw new IllegalArgumentException("模型槽位无效或重复");
            }
        }
        if (config.getExecutionMode() == ExecutionMode.PYTHON_AGENT) {
            if (!slots.equals(EnumSet.of(ModelSlot.ASR, ModelSlot.LLM, ModelSlot.TTS))) {
                throw new IllegalArgumentException("Python Agent 必须提供 asr/llm/tts 三个模型 DTO");
            }
            config.setProvider("customize");
            for (var model : config.getModels()) {
                if (model.getProvider() == null) { throw new IllegalArgumentException("模型 DTO 缺少 provider"); }
                require(model.getModel(), "模型名称");
                require(model.getEndpoint(), "Python 模型 endpoint");
            }
        } else {
            if (!slots.isEmpty() && !slots.equals(EnumSet.of(ModelSlot.REALTIME))) {
                throw new IllegalArgumentException("Java 端到端模式仅使用 realtime 模型槽");
            }
            var model = config.boundModel(ModelSlot.REALTIME);
            if (model != null) {
                if (blank(config.getProvider()) && model.getProvider() != null) { config.setProvider(model.getProvider().getKey()); }
                if (blank(config.getModel())) { config.setModel(model.getModel()); }
                if (blank(config.getUrl())) { config.setUrl(model.getEndpoint()); }
                if (config.getVoice() == null) { config.setVoice(model.getVoice()); }
                if (config.getModelParams().isEmpty()) { config.setModelParams(model.getParams() == null ? Map.of() : model.getParams()); }
            }
            require(config.getProvider(), "Java 模型 provider"); require(config.getModel(), "模型名称");
            if ("customize".equalsIgnoreCase(config.getProvider())) {
                throw new IllegalArgumentException("customize 应使用 PYTHON_AGENT 模式");
            }
        }
        if (config.getTurnDetectionThreshold() != null && (config.getTurnDetectionThreshold() < 0
                || config.getTurnDetectionThreshold() > 1 || !Double.isFinite(config.getTurnDetectionThreshold()))) {
            throw new IllegalArgumentException("VAD 阈值须在 0 到 1 之间");
        }
        if (config.getSilenceDurationMs() != null && config.getSilenceDurationMs() <= 0) {
            throw new IllegalArgumentException("断句静音时长须为正数");
        }
        return config;
    }

    private static void require(String value, String name) {
        if (blank(value)) { throw new IllegalArgumentException("会话 DTO 缺少 " + name); }
    }
    private static boolean blank(String s) { return s == null || s.isBlank(); }

    private static void applyRuntime(RealtimeSessionConfig config) {
        var typed = config.getRuntime();
        if (typed == null) { return; }
        var values = new java.util.LinkedHashMap<>(config.getRuntimeConfig());
        typed.toMap().forEach((key, value) -> {
            if (value instanceof Map<?, ?> part) {
                var merged = new java.util.LinkedHashMap<String, Object>();
                if (values.get(key) instanceof Map<?, ?> existing) {
                    existing.forEach((k, v) -> merged.put(k.toString(), v));
                }
                part.forEach((k, v) -> merged.put(k.toString(), v));
                values.put(key, merged);
            } else { values.put(key, value); }
        });
        config.setRuntimeConfig(values);
        if (typed.getVad() != null) {
            var vad = typed.getVad();
            if (vad.getThreshold() != null) { config.setTurnDetectionThreshold(vad.getThreshold()); }
            if (vad.getSilenceDurationMs() != null) {
                config.setSilenceDurationMs(Math.toIntExact(vad.getSilenceDurationMs()));
            }
        }
        if (typed.getIdle() != null) {
            var idle = typed.getIdle();
            if (idle.getTimeoutMs() != null) { config.setIdleTimeoutMs(Math.toIntExact(idle.getTimeoutMs())); }
            if (idle.getHangupCount() != null) { config.setIdleHangupCount(idle.getHangupCount()); }
            if (idle.getPrompt() != null) { config.setIdlePromptFallback(idle.getPrompt()); }
            if (idle.getHangupText() != null) { config.setIdleHangupText(idle.getHangupText()); }
        }
    }
    private static void json(Object value, int depth) {
        if (depth > 32) { throw new IllegalArgumentException("配置嵌套过深"); }
        if (value == null || value instanceof String || value instanceof Boolean) { return; }
        if (value instanceof Number number) {
            if (!Double.isFinite(number.doubleValue())) { throw new IllegalArgumentException("配置数字必须有限"); }
            return;
        }
        if (value instanceof Map<?, ?> map) {
            for (var entry : map.entrySet()) {
                if (!(entry.getKey() instanceof String)) { throw new IllegalArgumentException("配置键必须是字符串"); }
                json(entry.getValue(), depth + 1);
            }
        } else if (value instanceof List<?> list) {
            for (var item : list) { json(item, depth + 1); }
        } else { throw new IllegalArgumentException("配置 DTO 只能包含纯数据，执行对象应通过业务扩展注入"); }
    }
}
