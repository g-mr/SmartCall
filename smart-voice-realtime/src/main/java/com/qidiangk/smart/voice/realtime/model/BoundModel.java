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
 * 每条绑定装配为一个 BoundModel；槽位（{@link #slot}）由所绑定模型的 type 决定。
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

    /** 槽位：realtime／llm／asr／tts（由模型 type 归并，框架据此路由） */
    @ToString.Include
    private String slot;

    /** 厂商标识（字典 MODEL_PROVIDER） */
    @ToString.Include
    private String provider;

    /** 模型定义中的适配器标识；历史配置允许为空。 */
    @ToString.Include
    private String adapter;

    /** 模型代码 */
    @ToString.Include
    private String model;

    /** 连接地址（Endpoint） */
    private String endpoint;

    /** 认证方式（none／api_key／aliyun_ak／aliyun_token／doubao_app／custom） */
    private String authType;

    /** 按认证方式提供凭证，API Key 使用 api_key 键。 */
    private Map<String, Object> authConfig = new HashMap<>(0);

    /** 厂商音色字符串；仅 tts／realtime 槽使用 */
    private String voice;

    /** 该智能体使用此模型的厂商扩展参数 */
    private Map<String, Object> params = new HashMap<>(0);
}
