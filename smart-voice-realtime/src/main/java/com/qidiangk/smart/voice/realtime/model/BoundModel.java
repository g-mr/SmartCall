package com.qidiangk.smart.voice.realtime.model;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;
import lombok.experimental.Accessors;

import java.util.HashMap;
import java.util.Map;

/**
 * 单个模型绑定的中立运行快照（厂商中立值对象）。
 * <br/>
 * 一个智能体按 provider 绑定一条（端对端 realtime）或三条（customize 的 llm/asr/tts）模型，
 * 每条绑定装配为一个 BoundModel；宿主将模型类型映射为框架槽位（{@link #slot}）。
 * <br/>
 * {@link #authConfig} 仅用于按通内存装配，禁止进入 toString／日志。
 *
 * @author mr.g
 */
@Data
@NoArgsConstructor
@Accessors(chain = true)
@ToString(onlyExplicitlyIncluded = true)
public class BoundModel {

	/** 框架槽位，由宿主映射后提供，框架据此路由。 */
	@ToString.Include
	private ModelSlot slot;

	/** 框架支持的模型厂商 */
	@ToString.Include
	private ModelProvider provider;

	/** 模型定义中的适配器标识；历史配置允许为空。 */
	@ToString.Include
	private ModelAdapter adapter;

	/** 模型代码 */
	@ToString.Include
	private String model;

	/** 连接地址（Endpoint） */
	private String endpoint;

	/** 认证方式（none／api_key／aliyun_ak／aliyun_token／doubao_app／custom） */
	private ModelAuthType authType = ModelAuthType.API_KEY;

	/** 按认证方式提供凭证，API Key 使用 {@link ModelAuthConfig#getApiKey()}。 */
	private ModelAuthConfig authConfig = new ModelAuthConfig();

	/** 厂商音色字符串；仅 tts／realtime 槽使用 */
	private String voice;

	/** 该智能体使用此模型的厂商扩展参数 */
	private Map<String, Object> params = new HashMap<>(0);

	/** 当前绑定使用 API Key 认证时返回对应凭证。 */
	public String apiKey() {
		return authConfig != null && (authType == null || authType == ModelAuthType.API_KEY)
				? authConfig.getApiKey() : null;
	}
}
