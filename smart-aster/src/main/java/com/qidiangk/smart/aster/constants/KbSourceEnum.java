package com.qidiangk.smart.aster.constants;

import com.fasterxml.jackson.annotation.JsonValue;
import com.mybatisflex.annotation.EnumValue;
import com.qidiangk.smart.common.enums.ArrayValuable;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;

/**
 * 知识库来源
 * <br/>
 * value 为 Integer（库列 tinyint 存 0/1/99）
 *
 * @author mr.g
 */
@Getter
@AllArgsConstructor
public enum KbSourceEnum implements ArrayValuable<Integer> {

    SYSTEM(0, "系统"),
    MAXKB(1, "MaxKB"),
    CUSTOM(99, "自定义");

    @EnumValue
    @JsonValue
    private final Integer value;
    private final String name;

    public static final Integer[] ARRAYS = Arrays.stream(values()).map(KbSourceEnum::getValue).toArray(Integer[]::new);

    @Override
    public Integer[] array() {
        return ARRAYS;
    }

    public static KbSourceEnum of(Integer value) {
        if (value == null) {
            return null;
        }
        for (KbSourceEnum item : values()) {
            if (item.value.equals(value)) {
                return item;
            }
        }
        return null;
    }
}
