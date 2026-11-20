package com.qidiangk.smart.voice.realtime.transfer;

import com.qidiangk.smart.voice.asterisk.agi.fastagi.support.AgiSupport;

/** 仅在原 AGI 线程执行；返回本次电话应用结果，不反向调用会话恢复。 */
@FunctionalInterface
public interface RealtimeTransferExecutor {
    TransferOutcome transfer(AgiSupport support, TransferRequest request);
}
