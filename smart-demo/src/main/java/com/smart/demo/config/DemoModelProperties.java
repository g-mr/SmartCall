package com.smart.demo.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** 示例会话使用的厂商凭证和部署地址。 */
@Getter
@ConfigurationProperties("smart.demo.models")
public class DemoModelProperties {
	private final DashScope dashscope = new DashScope();
	private final Doubao doubao = new Doubao();
	private final DeepSeek deepseek = new DeepSeek();
	private final OpenAI openai = new OpenAI();
	private final Aliyun aliyun = new Aliyun();

	@Getter
	@Setter
	public static class DashScope {
		private String host;
		private String apiKey;
	}

	@Getter
	@Setter
	public static class Doubao {
		private String appId;
		private String accessToken;
	}

	@Getter
	@Setter
	public static class DeepSeek {
		private String apiKey;
	}

	@Getter
	@Setter
	public static class OpenAI {
		private String endpoint;
		private String apiKey;
	}

	@Getter
	@Setter
	public static class Aliyun {
		private String akId;
		private String akSecret;
		private String appKey;
	}
}
