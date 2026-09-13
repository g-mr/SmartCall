package com.qidiangk.smart.aster.realtime.skill.utils;

import cn.hutool.core.util.NumberUtil;
import cn.hutool.json.JSONObject;
import com.qidiangk.smart.aster.constants.JsonSchemaTypeEnum;
import com.qidiangk.smart.aster.realtime.skill.dto.ActionDTO;
import lombok.experimental.UtilityClass;
import top.jpower.core.util.utils.Fc;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 工具入参轻量校验器：依据下发模型的 parameters JSON Schema 校验模型返回的 arguments。
 * <p>
 * 做轻量校验，聚焦必填缺失、枚举越界、类型明显不符三类高频问题，不引入 JSON Schema 全量校验库。
 * 校验错误以中文短语返回，由调用方拼装成回传模型的 output，驱动模型补全参数后重新调用。
 *
 * @author mr.g
 */
@UtilityClass
public class SkillParamValidator {

    /**
     * 校验模型入参是否符合 parameters JSON Schema。
     *
     * @param schema 下发模型的 parameters JSON Schema（强类型 {@link ActionDTO.Parameters}，为空表示无参工具，直接放行）
     * @param args   模型生成的入参（可为 null，按空参数处理）
     * @return 校验错误短语列表，空集合表示通过
     */
    public List<String> validate(ActionDTO.Parameters schema, JSONObject args) {
        List<String> errors = new ArrayList<>();
        if (Fc.isNull(schema)) {
            return errors;
        }
        JSONObject value = Fc.notNull(args) ? args : new JSONObject();
        Map<String, ActionDTO.Parameters.Property> properties =
                Fc.notNull(schema.getProperties()) ? schema.getProperties() : Map.of();

        // 1) 必填校验：required 中每个参数须存在且非空白（contextParams 注入项除外）
        if (Fc.isNotEmpty(schema.getRequired())) {
            for (String name : schema.getRequired()) {
                if (Fc.isBlank(name)) {
                    continue;
                }
                if (isMissing(value, name)) {
                    errors.add("缺少必填参数[" + name + "]" + describe(properties, name));
                }
            }
        }

        // 2) 枚举/类型校验：仅针对模型实际传入的参数，未传的非必填参数不校验
        for (Map.Entry<String, ActionDTO.Parameters.Property> entry : properties.entrySet()) {
            String name = entry.getKey();
            ActionDTO.Parameters.Property prop = entry.getValue();
            if (Fc.isBlank(name) || isMissing(value, name) || Fc.isNull(prop)) {
                continue;
            }
            Object actual = value.get(name);
            List<Object> enums = prop.getEnumValues();
            if (Fc.isNotEmpty(enums) && !enums.contains(actual)) {
                errors.add("参数[" + name + "]取值应为" + enums + "之一" + describe(properties, name));
            } else if (Fc.notNull(prop.getType()) && !typeMatches(prop.getType(), actual)) {
                errors.add("参数[" + name + "]类型应为" + prop.getType().getValue() + describe(properties, name));
            }
        }
        return errors;
    }

    /** 缺失判定：键不存在，或值为 null / 空白字符串 */
    private boolean isMissing(JSONObject args, String name) {
        if (!args.containsKey(name)) {
            return true;
        }
        Object actual = args.get(name);
        return Fc.isEmpty(actual);
    }

    /**
     * 基础类型匹配（宽松）：动作执行时参数多会字符串化透传，模型偶发把数字/布尔填成字符串不应拒绝，
     * 仅拦截结构性错误（标量↔数组/对象、非数值字符串填 number）
     */
    private boolean typeMatches(JsonSchemaTypeEnum type, Object value) {
        return switch (type) {
            case STRING -> !(value instanceof Map) && !(value instanceof Collection) && !value.getClass().isArray();
            case INTEGER, NUMBER -> value instanceof Number
                    || (value instanceof CharSequence cs && NumberUtil.isNumber(cs));
            case BOOLEAN -> value instanceof Boolean
                    || (value instanceof CharSequence cs
                        && ("true".equalsIgnoreCase(cs.toString()) || "false".equalsIgnoreCase(cs.toString())));
            case ARRAY -> value instanceof Collection || value.getClass().isArray();
            case OBJECT -> value instanceof Map;
        };
    }

    /** 附带参数描述，帮助模型理解语义后补全 */
    private String describe(Map<String, ActionDTO.Parameters.Property> properties, String name) {
        ActionDTO.Parameters.Property prop = properties.get(name);
        if (Fc.notNull(prop) && Fc.isNotBlank(prop.getDescription())) {
            return "（" + prop.getDescription() + "）";
        }
        return "";
    }
}
