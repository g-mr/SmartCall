package com.qidiangk.smart.voice.realtime.function;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 模型发起的工具调用请求，厂商中立的统一结构。
 *
 * @author mr.g
 */
@Data
@Accessors(chain = true)
public class FunctionCallRequest {

    /** 调用ID（回传执行结果时原样带回，用于协议侧关联） */
    private String callId;

    /** 工具名称 */
    private String name;

    /** 模型生成的调用参数（JSON 字符串） */
    private String arguments;
}
