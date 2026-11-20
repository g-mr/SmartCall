package com.qidiangk.smart.voice.realtime.routing;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;

/**
 * 内部命令执行结果 ACK（方案 §5.3 L346）：区分 {@code accepted}（已受理，异步执行中）、{@code completed}（已完成）、
 * {@code failed}（校验或执行失败）。超时后调用方可用同 {@code commandId} 查询结果。
 *
 * @author mr.g
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RealtimeCommandResult implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    public enum Status {
        /** 已受理，执行中（异步）。 */
        ACCEPTED,
        /** 已成功完成。 */
        COMPLETED,
        /** 校验或执行失败。 */
        FAILED,
        REJECTED,
        EXPIRED,
        UNKNOWN
    }

    private String commandId;
    private Status status;
    private String message;

    public static RealtimeCommandResult completed(String commandId) {
        return RealtimeCommandResult.builder().commandId(commandId).status(Status.COMPLETED).build();
    }

    public static RealtimeCommandResult accepted(String commandId) {
        return RealtimeCommandResult.builder().commandId(commandId).status(Status.ACCEPTED).build();
    }

    public static RealtimeCommandResult failed(String commandId, String message) {
        return RealtimeCommandResult.builder().commandId(commandId).status(Status.FAILED).message(message).build();
    }

    public static RealtimeCommandResult rejected(String id, String message) {
        return RealtimeCommandResult.builder().commandId(id).status(Status.REJECTED).message(message).build();
    }

    public static RealtimeCommandResult unknown(String id, String message) {
        return RealtimeCommandResult.builder().commandId(id).status(Status.UNKNOWN).message(message).build();
    }

    /** 是否视为成功（completed 或 accepted）。 */
    public boolean isSuccess() {
        return status == Status.COMPLETED || status == Status.ACCEPTED;
    }
}
