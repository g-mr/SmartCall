package com.qidiangk.smart.voice.realtime.api;

import com.qidiangk.smart.voice.realtime.function.FunctionCallHandler;
import com.qidiangk.smart.voice.realtime.intercept.RealtimeTurnInterceptor;
import com.qidiangk.smart.voice.realtime.record.RealtimeCallRecorder;
import java.util.List;

/** 可执行扩展与可序列化的会话配置分离。实例本身不可变，运行状态放入每通 TurnContext。 */
public record RealtimeCallExtensions(List<RealtimeTurnInterceptor> interceptors,
                                     List<FunctionCallHandler> functionHandlers,
                                     RealtimeCallRecorder recorder) {
    public static final RealtimeCallExtensions NONE = new RealtimeCallExtensions(List.of(), List.of(), r -> { });
    public RealtimeCallExtensions {
        interceptors = interceptors == null ? List.of() : List.copyOf(interceptors);
        functionHandlers = functionHandlers == null ? List.of() : List.copyOf(functionHandlers);
        recorder = recorder == null ? r -> { } : recorder;
    }
}
