package com.qidiangk.smart.aster.realtime.knowledge.retriever;

/**
 * 知识库检索异常：实现内部失败（超时/解析错误/来源不支持）统一抛出，
 * 由调用方 fail-open 收敛，绝不透传底层异常拖垮通话。
 *
 * @author mr.g
 */
public class KbRetrievalException extends RuntimeException {

    public KbRetrievalException(String message) {
        super(message);
    }

    public KbRetrievalException(String message, Throwable cause) {
        super(message, cause);
    }
}
