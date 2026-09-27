package com.qidiangk.smart.aster.utils;

import cn.hutool.core.collection.ListUtil;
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
import com.qidiangk.smart.aster.dbs.entity.agent.AgentDO;
import com.qidiangk.smart.aster.dbs.entity.agent.AgentProfileDO;
import com.qidiangk.smart.aster.dbs.entity.variable.VariableDO;
import com.qidiangk.smart.aster.pojo.dto.VariableInfoDTO;
import lombok.experimental.UtilityClass;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.text.StringSubstitutor;
import top.jpower.core.util.constants.StringPool;
import top.jpower.core.util.utils.Fc;
import top.jpower.core.util.utils.JsonUtil;
import top.jpower.core.util.utils.MapUtil;
import top.jpower.core.util.utils.StringUtil;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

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

    /** 用户画像占位符前缀，形如 ${用户画像.<画像模版ID>.<画像名称>} */
    private static final String PROFILE_PLACEHOLDER_PREFIX = "用户画像";
    /** 用户画像占位符起始标记（用于快速判定 + subBetweenAll 抽取主体） */
    private static final String PROFILE_PLACEHOLDER_START = "${" + PROFILE_PLACEHOLDER_PREFIX + ".";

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
            Object converted = VariableUtil.convert(value, VariableTypeEnum.of(info.getType()));
            if (Fc.isNull(converted)) {
                log.warn("[Variable] 变量 {} 类型转换结果为空, label={}, type={}, value={}, 替换为\"无\"", variableName, info.getLabel(), info.getType(), value);
                return DEFAULT_VALUE;
            }
            return converted;
        } catch (Exception e) {
            log.warn("[Variable] 变量 {} 类型转换失败, label={}, type={}, value={}, 替换为\"无\"", variableName, info.getLabel(), info.getType(), value);
            return DEFAULT_VALUE;
        }
    }

    /**
     * 获取占位符中的key
     *
     * @param namePlaceholder 占位符字面量，例如 {@code ${123.姓名}}
     * @return 命中的姓名值；占位符为空/非法或未命中时返回空串
     */
    public String getNamePlaceholderKey(String namePlaceholder) {
        if (Fc.isBlank(namePlaceholder)) {
            return "";
        }
        String trimmed = namePlaceholder.trim();
        if (!trimmed.startsWith("${") || !trimmed.endsWith("}") || trimmed.length() <= 3) {
            return "";
        }
        return trimmed.substring(2, trimmed.length() - 1);
    }

    /**
     * 从占位符主体（形如 {@code <ID>.<名称>}）中提取ID。
     *
     * @param body 占位符主体
     * @return ID
     */
    public Long parseId(String body) {
        if (Fc.isBlank(body)) {
            return null;
        }
        List<String> parts = StringUtil.split(body, StringPool.DOT);
        if (Fc.isEmpty(parts) || Fc.isBlank(parts.get(0))) {
            return null;
        }
        try {
            return Long.parseLong(parts.get(0).trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * 从提示词中抽取所有形如 {@code ${用户画像.<ID>.<名称>}} 的主体部分（不包含前后缀）。
     *
     * @param instructions 提示词原文
     * @return 占位符主体列表；instructions 为空或未命中时返回空列表（非 {@code null}）
     */
    public List<String> queryProfileIdFirst(String instructions) {
        if (Fc.isBlank(instructions) || !instructions.contains(PROFILE_PLACEHOLDER_START)) {
            return List.of();
        }
        List<String> bodies = ListUtil.of(StringUtil.subBetweenAll(instructions, PROFILE_PLACEHOLDER_START, "}"));
        return Fc.isEmpty(bodies) ? List.of() : bodies;
    }

    /**
     * 将提示词中的用户画像占位符渲染为 {@link AgentProfileDO#getTemplate()} 内容。
     * <p>
     * 兼容 profiles 为空/部分命中/template 为空的情况，统一以空串兜底，避免占位符原样播报。
     *
     * @param profiles 数据库命中的画像列表（可为 {@code null}/空）
     * @param agent    智能体（就地更新 instructions）
     * @param bodies   已去重的占位符主体列表
     */
    public void resolveProfilePlaceholders(List<AgentProfileDO> profiles, AgentDO agent, List<String> bodies) {
        if (Fc.isNull(agent) || Fc.isEmpty(bodies)) {
            return;
        }
        Map<Long, String> templateMap = Fc.isEmpty(profiles) ? Map.of() : profiles.stream()
                .filter(p -> Fc.notNull(p.getId()) && Fc.isNotBlank(p.getTemplate()))
                .collect(Collectors.toMap(AgentProfileDO::getId, AgentProfileDO::getTemplate, (a, b) -> a));

        Map<String, String> replacements = new HashMap<>(bodies.size());
        for (String body : bodies) {
            Long id = parseId(body);
            String template = Fc.isNull(id) ? "" : templateMap.getOrDefault(id, "");
            replacements.put(PROFILE_PLACEHOLDER_PREFIX + "." + body, template);
        }
        agent.setInstructions(StringSubstitutor.replace(agent.getInstructions(), replacements));
    }

}
