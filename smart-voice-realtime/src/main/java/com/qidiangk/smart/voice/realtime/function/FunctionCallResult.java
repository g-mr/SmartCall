package com.qidiangk.smart.voice.realtime.function;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 工具调用执行结果，由业务侧构造后经会话回传模型驱动后续应答。
 *
 * @author mr.g
 */
@Data
@Accessors(chain = true)
public class FunctionCallResult {

    /** 对应的调用ID（与 {@link FunctionCallRequest#getCallId()} 一致） */
    private String callId;

    /** 执行结果（JSON 字符串或纯文本，由模型提示词约定格式） */
    private String output;

    /** 是否执行成功（失败时模型可据此做降级应答） */
    private boolean success = true;

    /** 回传结果后是否触发模型新一轮响应（默认 true）；系统已自行播报时置 false，仅回传结果收尾工具调用 */
    private boolean triggerResponse = true;

    public static FunctionCallResult success(String callId, String output) {
        return new FunctionCallResult().setCallId(callId).setOutput(output);
    }

    public static FunctionCallResult fail(String callId, String output) {
        return new FunctionCallResult().setCallId(callId).setOutput(output).setSuccess(false);
    }
}
