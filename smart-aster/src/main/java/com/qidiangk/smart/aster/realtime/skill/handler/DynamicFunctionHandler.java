package com.qidiangk.smart.aster.realtime.skill.handler;

import cn.hutool.core.collection.ListUtil;
import cn.hutool.core.thread.ThreadUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.qidiangk.smart.aster.constants.SkillActionTypeEnum;
import com.qidiangk.smart.aster.constants.SkillRuleTypeEnum;
import com.qidiangk.smart.aster.dbs.entity.agent.AgentSkillDO;
import com.qidiangk.smart.aster.realtime.function.FunctionCallHandler;
import com.qidiangk.smart.aster.realtime.function.FunctionCallRequest;
import com.qidiangk.smart.aster.realtime.function.FunctionCallResult;
import com.qidiangk.smart.aster.realtime.intercept.TurnContext;
import com.qidiangk.smart.aster.realtime.skill.dto.ActionDTO;
import com.qidiangk.smart.aster.realtime.skill.dto.RuleDTO;
import com.qidiangk.smart.aster.realtime.skill.engine.SkillActionExecutor;
import com.qidiangk.smart.aster.realtime.skill.utils.SkillConstants;
import com.qidiangk.smart.aster.realtime.skill.utils.SkillParamValidator;
import lombok.extern.slf4j.Slf4j;
import top.jpower.core.util.utils.Fc;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * 数据库驱动的工具型技能处理器（skillType=FUNCTION，HTTP 三方调用/挂机/转人工/播报等动作统一入口）：
 * 技能编码作为模型路由键，技能描述作为模型调用依据。
 * <br/>
 * 本类仅负责 FunctionCall 协议适配（工具元数据下发、异步化、回调生命周期），
 * 动作执行统一委托 {@link SkillActionExecutor}（与拦截器型技能共用同一套动作实现）。
 *
 * @author mr.g
 */
@Slf4j
public class DynamicFunctionHandler implements FunctionCallHandler {

    /**
     * parameters Schema 转换专用 ObjectMapper：与全局 Jackson 配置隔离，
     * 保证下发模型的协议键名/取值稳定（仅依赖 DTO 上的 @JsonProperty/@JsonValue/@JsonInclude 标准注解）；
     * 构造后不再变更，线程安全可静态共享
     */
    private static final ObjectMapper SCHEMA_MAPPER = new ObjectMapper();

    /** parameters Schema 目标类型（协议 Map 形态） */
    private static final TypeReference<Map<String, Object>> SCHEMA_TYPE = new TypeReference<>() {
    };

    /** 本实例绑定的技能记录 */
    private final AgentSkillDO skill;

    /** 动作执行器 */
    private final SkillActionExecutor executor;

    public DynamicFunctionHandler(AgentSkillDO skill, SkillActionExecutor executor) {
        this.skill = skill;
        this.executor = executor;
    }

    /** 组装下发模型的工具定义（技能描述即模型判定"何时调用"的唯一依据；配置了 parameters Schema 的动作下发其参数结构） */
    @Override
    public Map<String, Object> toolDefinition() {

        List<RuleDTO.Rule> rules = (Fc.isNull(skill.getConditionJson()) ||  Fc.isNull(skill.getConditionJson().getRules())) ? ListUtil.empty() : skill.getConditionJson().getRules();
        String description = rules.stream()
                .filter(rule -> Fc.equalsValue(rule.getType(), SkillRuleTypeEnum.MODEL))
                .findFirst().map(rule -> {
                    return (RuleDTO.Model) rule;
                }).map(RuleDTO.Model::getPrompt).orElse(skill.getDescription());

        Map<String, Object> tool = new LinkedHashMap<>();
        tool.put("type", "function");
        tool.put("name", skill.getSkillCode());
        tool.put("description", description);
        tool.put("parameters", parametersSchema());
        return tool;
    }

    @Override
    public boolean supports(FunctionCallRequest request) {
        return skill.getSkillCode().equals(request.getName());
    }

    /**
     * 动作执行切换业务线程池（三方调用/挂机/转接内含 HTTP 与 AMI 等待，不得占用模型事件回调线程）；
     * 无论成功或失败，回调必须且仅能执行一次，否则模型将一直等待
     */
    @Override
    public void handle(FunctionCallRequest request, TurnContext context, Consumer<FunctionCallResult> callback) {
        String callId = request.getCallId();
        ThreadUtil.execAsync(() -> {
            try {
                JSONObject args = Fc.isBlank(request.getArguments())
                        ? new JSONObject() : JSONUtil.parseObj(request.getArguments());
                // 执行前按下发模型的 parameters JSON Schema 校验入参：必填缺失/类型枚举不符时明确回传问题项，
                // 驱动模型补全后重新调用，避免带着残缺参数打三方接口导致请求失败或行为异常
                List<String> violations = validateArgs(args);
                if (Fc.isNotEmpty(violations)) {
                    String detail = String.join("；", violations);
                    log.warn("[Skill] 工具[{}]参数校验未通过, callId={}==>>{}", skill.getSkillCode(), callId, detail);
                    callback.accept(FunctionCallResult.fail(callId, invalidArgsOutput(detail)));
                    return;
                }
                String output = executor.executeFromTool(skill.getActionJson(), args, context);
                log.info("[Skill] 工具[{}]执行完成, callId={}, 动作={}", skill.getSkillCode(), callId,
                        skill.getActionJson().getType());
                // 系统已直接播报（REPLACED_AI_OUTPUT）时不再触发模型应答，仅回传结果收尾工具调用
                boolean triggerResponse = !SkillConstants.REPLACED_AI_OUTPUT.equals(output);
                callback.accept(FunctionCallResult.success(callId, output).setTriggerResponse(triggerResponse));
            } catch (Exception e) {
                log.warn("[Skill] 工具[{}]执行异常, callId={}==>>{}", skill.getSkillCode(), callId, e.getMessage());
                // 失败也必须回调
                callback.accept(FunctionCallResult.fail(callId, failOutput()));
            }
        });
    }

    // ─────────────────────────── 内部支撑 ───────────────────────────

    /**
     * 组装下发模型的 parameters JSON Schema（Map 形态，协议键名 type/properties/required/enum 固定）：
     * 由 Jackson 依据 DTO 上的 @JsonProperty（enum 键名）、@JsonValue（小写类型值）、@JsonInclude（跳过空值）
     * 直接映射为协议 Map，免去逐字段手工构造；未配置参数时以空 Parameters 兜底，下发空 object Schema 保证工具定义结构合法；
     * 末尾剔除退化配置项（空参数名/空参数结构），与历史实现保持一致并避免向模型下发非法 properties
     */
    private Map<String, Object> parametersSchema() {
        ActionDTO.Parameters parameters = skill.getActionJson().getParameters();
        if (Fc.isNull(parameters)) {
            parameters = new ActionDTO.Parameters();
        }
        Map<String, Object> schema = SCHEMA_MAPPER.convertValue(parameters, SCHEMA_TYPE);
        if (schema.get("properties") instanceof Map<?, ?> raw) {
            @SuppressWarnings("unchecked")
            Map<String, Object> props = (Map<String, Object>) raw;
            props.keySet().removeIf(Fc::isBlank);
            props.values().removeIf(Fc::isNull);
        }
        return schema;
    }

    /**
     * 按解析出的 parameters JSON Schema 校验模型入参（任意动作类型通用，未配置 Schema 直接放行）；
     * contextParams 为 HTTP 专属的服务端注入项（{@link SkillActionExecutor} 的 HTTP 调用会以其填充请求参数），
     * 不要求模型提供，故排除在必填校验外，避免假阳性拒绝
     */
    private List<String> validateArgs(JSONObject args) {
        return SkillParamValidator.validate(skill.getActionJson().getParameters(), args);
    }

    /** 参数校验失败回传：仅 output 送达模型（success 标志不下发），故错误项与修正指引都写进 output */
    private String invalidArgsOutput(String detail) {
        return new JSONObject()
                .set("error", "工具参数校验未通过：" + detail)
                .set("hint", "请补全上述参数后重新调用本工具；若参数需用户提供，请先自然地向用户询问，不要编造")
                .toString();
    }

    /** 失败提示按动作类型区分：三方调用故障引导稍后再试，纯动作失败引导继续正常对话 */
    private String failOutput() {
        return Fc.notNull(skill.getActionJson()) && SkillActionTypeEnum.HTTP == skill.getActionJson().getType()
                ? "{\"error\":\"服务暂时不可用，请致歉并引导用户稍后再试\"}"
                : "{\"error\":\"动作执行失败，请致歉并继续正常对话\"}";
    }
}
