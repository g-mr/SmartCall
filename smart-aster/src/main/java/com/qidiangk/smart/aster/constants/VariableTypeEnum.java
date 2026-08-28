package com.qidiangk.smart.aster.constants;

import cn.hutool.core.util.StrUtil;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 动态变量类型枚举（variable_info 中 type 字段的取值）
 *
 * @author mr.g
 */
@Getter
@AllArgsConstructor
public enum VariableTypeEnum {

    /**
     * 字符串
     */
    STRING("string"),
    /**
     * 数字
     */
    NUMBER("number"),
    /**
     * 日期（年月日）
     */
    DATE("date"),
    /**
     * 日期时间（年月日时分）
     */
    DATETIME("datetime");

    private final String value;

    /**
     * 按类型值解析枚举（大小写不敏感），空值或未知类型返回 null
     *
     * @param value 类型值
     * @return 对应枚举，无匹配时返回 null
     * @author mr.g
     **/
    public static VariableTypeEnum of(String value) {
        if (StrUtil.isBlank(value)) {
            return null;
        }
        for (VariableTypeEnum type : values()) {
            if (StrUtil.equalsIgnoreCase(type.value, value)) {
                return type;
            }
        }
        return null;
    }

}
