package com.qidiangk.smart.maxkb.client.po.knowledge;

import lombok.Builder;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * hit_test 请求体；字段用 camelCase，由全局 Jackson SNAKE_CASE 策略自动序列化为 query_text/top_number/search_mode
 *
 * @author mr.g
 */
@Data
@Builder
public class HitTestBO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** → query_text */
    private String queryText;
    /** → top_number */
    private Integer topNumber;
    /** → similarity */
    private Double similarity;
    /** → search_mode（MaxKB 术语：embedding/keywords/blend） */
    private String searchMode;
}
