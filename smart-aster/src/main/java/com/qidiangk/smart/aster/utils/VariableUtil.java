package com.qidiangk.smart.aster.utils;

import cn.hutool.core.convert.Convert;
import cn.hutool.core.date.DatePattern;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.exceptions.ExceptionUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpRequest;
import cn.hutool.http.Method;
import cn.hutool.json.JSON;
import cn.hutool.json.JSONUtil;
import com.qidiangk.smart.aster.constants.MethodEnum;
import com.qidiangk.smart.aster.constants.VariableTypeEnum;
import com.qidiangk.smart.aster.dbs.entity.variable.VariableDO;
import com.qidiangk.smart.aster.pojo.dto.VariableInfoDTO;
import lombok.experimental.UtilityClass;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.text.StringSubstitutor;
import top.jpower.core.util.utils.Fc;
import top.jpower.core.util.utils.JsonUtil;
import top.jpower.core.util.utils.MapUtil;

import java.util.HashMap;
import java.util.Map;

/**
 * 动态变量值类型转换工具
 * <br/>
 * 按 variable_info 定义的 type 做类型转换，date/datetime 转为中文播报格式
 *
 * @author mr.g
 */
@Slf4j
@UtilityClass
public class VariableUtil {

    /** 第三方接口超时时间（ms），单个请求与整体等待共用 */
    public final int HTTP_TIMEOUT_MS = 5000;
    /** 取不到值时的占位默认值 */
    public final String DEFAULT_VALUE = "无";

    /**
     * 按变量类型转换值，类型为 null 或未知时原值返回
     *
     * @param value 原始值
     * @param type  目标类型枚举
     * @return 转换后的值
     * @author mr.g
     **/
    public Object convert(Object value, VariableTypeEnum type) {
        if (type == null) {
            return value;
        }
        return switch (type) {
            case STRING -> Convert.toStr(value);
            case NUMBER -> Convert.toNumber(value);
            case DATE -> DateUtil.format(Convert.toDate(value), DatePattern.CHINESE_DATE_PATTERN);
            case DATETIME -> DateUtil.format(Convert.toLocalDateTime(value), DatePattern.CHINESE_DATE_TIME_PATTERN);
        };
    }

    /**
     * 按类型值字符串转换值（大小写不敏感），空值或未知类型原值返回
     *
     * @param value 原始值
     * @param type  目标类型值（string/number/date/datetime）
     * @return 转换后的值
     * @author mr.g
     **/
    public Object convert(Object value, String type) {
        return convert(value, VariableTypeEnum.of(type));
    }

    /**
     * 请求单个变量的第三方接口并按 variable_info 提取变量值
     *
     * @param variable 变量配置
     * @param builtins 内置占位符（用于替换 headers/params 中的 ${xxx}）
     * @return 变量值 Map（label -> 值）
     * @author mr.g
     **/
    public Map<String, Object> fetchVariable(VariableDO variable, Map<String, Object> builtins) {
        Map<String, Object> values = new HashMap<>();
        try {
            // 请求前替换 headers/params 值中的 ${xxx} 占位符
            Map<String, String> headers = MapUtil.edit(variable.getHeaders(), entry->{
                entry.setValue(StringSubstitutor.replace(entry.getValue(), builtins));
                return entry;
            });

            Map<String, Object> params = MapUtil.edit(variable.getForms(), entry->{
                entry.setValue(StringSubstitutor.replace(Fc.toStr(entry.getValue()), builtins));
                return entry;
            });

            HttpRequest request = HttpRequest.of(variable.getUrl())
                    .method(MethodEnum.valueOf(StrUtil.toUpperCase(variable.getMethod())).toHuTool())
                    .timeout(HTTP_TIMEOUT_MS)
                    .headerMap(headers, true);
            if (StrUtil.equalsAnyIgnoreCase(variable.getMethod(), Method.POST.name(), Method.PUT.name())) {
                request.body(JsonUtil.toJson(params));
            } else {
                request.form(params);
            }

            String body = request.execute().body();
            JSON json = JSONUtil.parse(body);
            if (Fc.isNotEmpty(variable.getVariableInfo())) {
                for (VariableInfoDTO info : variable.getVariableInfo()) {
                    values.put(variable.getId()+"."+info.getLabel(), extractValue(variable.getName(), json, info));
                }
            }
        } catch (Exception e) {
            // 接口请求失败不中断通话流程，未取到的占位符最终替换为“无”
            log.error("[Variable] 第三方接口请求失败, 变量={}, url={}, 原因==>>{}", variable.getName(), variable.getUrl(), ExceptionUtil.stacktraceToString(e));
        }
        return values;
    }

    /**
     * 按 variable_info 定义的 JSON 路径提取变量值并做类型转换，失败时替换为“无”
     *
     * @param variableName 变量名称（日志用）
     * @param json         第三方接口响应 JSON
     * @param info         变量定义（label/value/type）
     * @return 变量值
     * @author mr.g
     **/
    public Object extractValue(String variableName, JSON json, VariableInfoDTO info) {
        Object value = null;
        try {
            value = Fc.toStr(JSONUtil.getByPath(json, info.getValue()), DEFAULT_VALUE);
        } catch (Exception e) {
            log.warn("[Variable] 变量 {} JSON路径 {} 无效, 替换为\"无\"", variableName, info.getValue());
        }
        try {
            return VariableUtil.convert(value, VariableTypeEnum.of(info.getType()));
        } catch (Exception e) {
            log.warn("[Variable] 变量 {} 类型转换失败, label={}, type={}, value={}, 替换为\"无\"", variableName, info.getLabel(), info.getType(), value);
            return DEFAULT_VALUE;
        }
    }

}
