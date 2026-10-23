package com.qidiangk.smart.aster.realtime.knowledge;

import com.qidiangk.smart.aster.realtime.function.FunctionCallHandler;
import com.qidiangk.smart.aster.realtime.intercept.RealtimeTurnInterceptor;

import java.util.List;

/**
 * KB 会话级装配结果（对标 {@code SkillRegistry.Bundle}，独立类型，不复用其嵌套 record）。
 *
 * @param interceptors 通道 I 拦截器（至多 1 个：多库合并进单拦截器，内部 per-KB 门控 + 并行检索）
 * @param handlers     通道 T 工具处理器（每个 function-KB 一个，模型按 code 路由）
 * @author mr.g
 */
public record KbBundle(List<RealtimeTurnInterceptor> interceptors,
                       List<FunctionCallHandler> handlers) {

    /** 无 KB 配置时的空装配结果（不进链、不下发工具，行为与现状完全一致） */
    public static final KbBundle EMPTY = new KbBundle(List.of(), List.of());
}
