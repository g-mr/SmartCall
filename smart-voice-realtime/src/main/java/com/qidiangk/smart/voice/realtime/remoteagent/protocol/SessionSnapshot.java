package com.qidiangk.smart.voice.realtime.remoteagent.protocol;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.qidiangk.smart.voice.realtime.model.RealtimeRuntimeConfig;
import lombok.Data;
import lombok.experimental.Accessors;

import java.util.List;
import java.util.Map;

/**
 * Java 权威会话快照，1:1 镜像 Python session_contract.py 的 SessionConfig，精确产出精确校验。
 *
 * @author mr.g
 * @see ControlCodec
 */
@Data
@Accessors(chain = true)
public class SessionSnapshot {

	/** 契约版本，恒为 1（对应 Python {@code schemaVersion: Literal[1]}）。 */
	private int schemaVersion = 1;
	private String snapshotId;
	/** 厂商标识；customize 走 stt/llm/tts 三槽，端对端走 realtime 单槽。 */
	private String provider;
	private String instructions;
	private String greeting;
	@JsonProperty("resume_answered_text")
	private String resumeAnsweredText;
	@JsonProperty("resume_unanswered_text")
	private String resumeUnansweredText;
	private RealtimeRuntimeConfig runtime;
	private AudioConfig audio;
	/** 端对端单槽；customize 恒为 null。 */
	private ModelConfig realtime;
	private ModelConfig stt;
	private ModelConfig llm;
	private ModelConfig tts;
	private List<FunctionDefinition> tools;
	/** {@code "auto"|"none"|"required"} 字符串，或 {@link FunctionChoice} 对象（Python 侧为二者联合）。 */
	private Object toolChoice;

	@Data
	@Accessors(chain = true)
	public static class AudioConfig {
		private AudioFormat input;
		private AudioFormat output;
	}

	/** 音频格式；注意此子树用 camelCase（{@code sampleRate}），与 runtime/model 子树的 snake_case 不同。 */
	@Data
	@Accessors(chain = true)
	public static class AudioFormat {
		/** {@code 8000|16000|24000|48000}。 */
		private int sampleRate;
		/** 恒为 1（单声道）。 */
		private int channels = 1;
		/** 恒为 {@code "s16le"}。 */
		private String encoding = "s16le";
	}

	/**
	 * 单槽模型配置。{@code auth} 取判别式联合（{@code type} ∈ api_key/aliyun_ak/aliyun_token/doubao_app），
	 * 因形状随 type 变化且由装配器按 {@code BoundModel.authType} 内联构造，这里用有序 Map 承载而非再建 4 个子类；
	 * 键名须与 session_contract.py 的 Auth 子模型逐一对齐（{@code api_key}/{@code ak_id}/{@code ak_secret}/{@code appkey}/
	 * {@code token_endpoint}/{@code region}/{@code token}/{@code expires_at}/{@code app_id}/{@code access_token}）。
	 */
	@Data
	@Accessors(chain = true)
	public static class ModelConfig {
		private String provider;
		/** 迁移期为空时省略，保持历史快照形状。 */
		@JsonInclude(JsonInclude.Include.NON_NULL)
		private String adapter;
		private String model;
		private String endpoint;
		private Map<String, Object> auth;
		private Map<String, Object> params;
		private String voice;
	}

	@Data
	@Accessors(chain = true)
	public static class FunctionDefinition {
		/** 恒为 {@code "function"}。 */
		private String type = "function";
		private String name;
		private String description;
		/** JSON Schema，须为 {@code {"type":"object", ...}}。 */
		private Map<String, Object> parameters;
	}

	@Data
	@Accessors(chain = true)
	public static class FunctionChoice {
		/** 恒为 {@code "function"}。 */
		private String type = "function";
		private String name;
	}
}
