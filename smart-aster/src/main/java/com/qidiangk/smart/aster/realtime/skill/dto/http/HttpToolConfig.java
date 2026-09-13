package com.qidiangk.smart.aster.realtime.skill.dto.http;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 三方 HTTP 接口调用配置（值对象）
 * <br/>
 * 作为 {@code ActionDTO.Http} 的基类承载接口地址/方式/超时/鉴权头等调用参数，
 * 同时被技能引擎的 HTTP 动作与 HTTP 工具处理器共用。
 *
 * @author mr.g
 */
@Data
@Accessors(chain = true)
public class HttpToolConfig {

    /** 请求方式 */
    public enum Method {
        GET, POST
    }

    /** POST 请求体形态 */
    public enum BodyType {
        /** form 表单 */
        FORM,
        /** JSON 报文 */
        JSON,
        /** 原始报文（XML 等，须配合 contentType 与 buildRawBody 钩子） */
        RAW
    }

    /** 三方接口地址 */
    private String url;

    /** 请求方式（默认 GET） */
    private Method method = Method.GET;

    /** POST 请求体形态（默认 FORM） */
    private BodyType bodyType = BodyType.FORM;

    /**
     * 请求头（鉴权头注入，如 Authorization/签名头等）：key=头名，value=固定值或含 ${变量} 占位符的模板
     * <br/>
     * 执行时以会话上下文变量（来电号码/通话ID/智能体动态变量等）替换占位符后注入；
     * 占位符无对应变量时跳过头，避免把 ${...} 原文注入请求。
     * 示例：{@code {"Authorization": "Bearer ${apiToken}"}}
     */
    private Map<String, String> headers = new LinkedHashMap<>();

    /**
     * 上下文参数注入：key=请求参数名，value=固定值或含 ${变量} 占位符的模板
     * <br/>
     * 执行时由模板层解析：模型已传同名参数则优先模型值，未传则以会话上下文变量
     * （来电号码/通话ID/智能体动态变量等）替换占位符后注入；占位符无对应变量时跳过。
     * 示例：{@code {"phone": "${phone}", "channel": "call"}}
     */
    private Map<String, String> contextParams = new LinkedHashMap<>();

    /** 超时（ms）：工具执行挂起会拖长用户等待，必须设上限 */
    private int timeoutMs = 5000;
}
