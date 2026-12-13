package com.qidiangk.smart.voice.realtime.model;

/**
 * 包装型端到端适配器：暴露被包装的原始适配器。
 * <br/>
 * 不经通话门控的场景（例如固定话术的离线合成）必须使用原始实现；而 Spring 容器里登记的是包装后的类型，
 * 按具体适配器类注入会取不到，因此统一经本接口取回。
 *
 * @author mr.g
 */
public interface DelegatingRealtimeModelAdapter {

	/** 被包装的原始适配器，永不为 null。 */
	RealtimeModelAdapter delegate();
}
