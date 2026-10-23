package com.qidiangk.smart.aster.constants;

import com.fasterxml.jackson.annotation.JsonValue;
import com.mybatisflex.annotation.EnumValue;
import com.qidiangk.smart.common.enums.ArrayValuable;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;

/**
 * 知识库检索方式（厂商中立的内部规范值）
 * <br/>
 * MaxKB hit_test 仅认 embedding/keywords/blend，故 hybrid 由 smart-maxkb 侧统一映射为 blend，
 * smart-aster 与 Feign 契约全程只使用内部术语。
 *
 * @author mr.g
 */
@Getter
@AllArgsConstructor
public enum SearchModeEnum implements ArrayValuable<String> {

    EMBEDDING("embedding", "向量检索"),
    KEYWORDS("keywords", "全文关键词检索"),
    HYBRID("hybrid", "混合检索");

    @EnumValue
    @JsonValue
    private final String value;
    private final String name;

    public static final String[] ARRAYS = Arrays.stream(values()).map(SearchModeEnum::getValue).toArray(String[]::new);

    @Override
    public String[] array() {
        return ARRAYS;
    }

    public static SearchModeEnum of(String value) {
        if (value == null) {
            return null;
        }
        for (SearchModeEnum item : values()) {
            if (item.value.equals(value)) {
                return item;
            }
        }
        return null;
    }

    public String maxKBMode() {
        return "hybrid".equalsIgnoreCase(this.value) ? "blend" : this.value;
    }
}
