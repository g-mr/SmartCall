package com.qidiangk.smart.aster.realtime.skill.utils;

import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.qidiangk.smart.aster.realtime.intercept.TurnContext;
import lombok.experimental.UtilityClass;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.text.StringSubstitutor;
import top.jpower.core.util.utils.Fc;

import java.util.HashMap;
import java.util.Map;

/**
 * 技能编排共享支撑（变量合并、占位符渲染、响应变量提取）
 *
 * @author mr.g
 */
@Slf4j
@UtilityClass
public class SkillSupport {

    /**
     * 会话变量视图：上下文属性的可变副本（会话建立期注入的固定变量与运行期写入变量同处一个命名空间），
     * 返回副本以隔离调用方的临时叠加（如 putAll），避免污染 {@link TurnContext#getAttributes()}
     */
    public Map<String, Object> mergedVariables(TurnContext context) {
        Map<String, Object> merged = new HashMap<>();
        if (Fc.notNull(context)) {
            merged.putAll(context.getAttributes());
        }
        return merged;
    }

    /**
     * 模板渲染：以会话变量替换 ${} 占位符（未命中的占位符保留原文）
     */
    public String render(String template, TurnContext context) {
        if (Fc.isBlank(template)) {
            return template;
        }
        return StringSubstitutor.replace(template, mergedVariables(context));
    }

    /**
     * 按映射路径从三方响应中提取变量：key=会话变量名，value=响应 JSON 的点路径（如 data.orderNo）
     */
    public Map<String, Object> extractVariables(String responseBody, Map<String, Object> mapping) {
        Map<String, Object> result = new HashMap<>();
        if (Fc.isBlank(responseBody) || Fc.isEmpty(mapping)) {
            return result;
        }
        try {
            JSONObject json = JSONUtil.parseObj(responseBody);
            mapping.forEach((name, path) -> {
                if (Fc.isBlank(name) || Fc.isNull(path)) {
                    return;
                }
                Object value = json.getByPath(Fc.toStr(path));
                if (Fc.notNull(value)) {
                    result.put(name, value);
                }
            });
        } catch (Exception e) {
            log.warn("[Skill] 三方响应解析失败, 跳过变量映射==>>{}", e.getMessage());
        }
        return result;
    }
}
