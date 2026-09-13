package com.qidiangk.smart.aster.constants;

import cn.hutool.core.util.StrUtil;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.mybatisflex.annotation.EnumValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 模型入参 JSON Schema 类型枚举（Function Calling parameters 中 type 字段的合法取值）
 * <br/>
 * 序列化统一输出小写类型值（下发模型与配置存储一致）；空值或未知类型解析为 null，
 * 保持宽松兼容不阻断技能加载（下发时兜底 object，校验时跳过类型判定）
 *
 * @author mr.g
 */
@Getter
@AllArgsConstructor
public enum JsonSchemaTypeEnum {

    /**
     * 字符串
     */
    STRING("string"),
    /**
     * 整数
     */
    INTEGER("integer"),
    /**
     * 数字（含小数）
     */
    NUMBER("number"),
    /**
     * 布尔值
     */
    BOOLEAN("boolean"),
    /**
     * 数组
     */
    ARRAY("array"),
    /**
     * 对象
     */
    OBJECT("object");

    @JsonValue
    @EnumValue
    private final String value;

    /**
     * 按类型值解析枚举（大小写不敏感），空值或未知类型返回 null
     *
     * @param value 类型值
     * @return 对应枚举，无匹配时返回 null
     * @author mr.g
     **/
    @JsonCreator
    public static JsonSchemaTypeEnum forValue(String value) {
        if (StrUtil.isBlank(value)) {
            return null;
        }
        for (JsonSchemaTypeEnum type : values()) {
            if (StrUtil.equalsIgnoreCase(type.value, value)) {
                return type;
            }
        }
        return null;
    }

}
