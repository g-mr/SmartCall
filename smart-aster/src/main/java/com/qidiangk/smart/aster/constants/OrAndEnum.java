package com.qidiangk.smart.aster.constants;

import com.fasterxml.jackson.annotation.JsonValue;
import com.mybatisflex.annotation.EnumValue;
import com.qidiangk.smart.common.enums.ArrayValuable;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @author mr.g
 */
@Getter
@AllArgsConstructor
public enum OrAndEnum implements ArrayValuable<OrAndEnum> {

    OR("OR"),
    AND("AND");

    @EnumValue
    @JsonValue
    private final String value;

    @Override
    public OrAndEnum[] array() {
        return values();
    }
}
