package com.qidiangk.smart.aster.realtime.knowledge.utils;

import java.util.concurrent.atomic.LongAdder;

/**
 * KB-RAG 轻量观测计数（进程级）。
 * <br/>
 * 计数发生在并行业务线程，故用 {@link LongAdder} 保证并发安全；仅用于结构化日志与后续接监控，
 * 不参与任何业务判定。
 *
 * @author mr.g
 */
public final class KbMetrics {

    private KbMetrics() {
    }

    /** 命中并注入 */
    private static final LongAdder HIT = new LongAdder();
    /** 无命中放行（fail-open） */
    private static final LongAdder MISS = new LongAdder();
    /** 陈旧/打断丢弃 */
    private static final LongAdder STALE_DROPPED = new LongAdder();
    /** 检索超时 */
    private static final LongAdder TIMEOUT = new LongAdder();
    /** 检索/注入异常 */
    private static final LongAdder ERROR = new LongAdder();

    public static void hit() {
        HIT.increment();
    }

    public static void miss() {
        MISS.increment();
    }

    public static void staleDropped() {
        STALE_DROPPED.increment();
    }

    public static void timeout() {
        TIMEOUT.increment();
    }

    public static void error() {
        ERROR.increment();
    }

    /** 计数快照（结构化日志用） */
    public static String snapshot() {
        return "hit=" + HIT.sum() + ",miss=" + MISS.sum() + ",stale=" + STALE_DROPPED.sum()
                + ",timeout=" + TIMEOUT.sum() + ",error=" + ERROR.sum();
    }
}
