package com.qidiangk.smart.aster.realtime.skill.engine;

import cn.hutool.core.util.PhoneUtil;
import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpUtil;
import cn.hutool.json.JSONObject;
import com.qidiangk.smart.aster.constants.SkillActionTypeEnum;
import com.qidiangk.smart.aster.constants.SkillHookPointEnum;
import com.qidiangk.smart.aster.realtime.intercept.RealtimeCallControl;
import com.qidiangk.smart.aster.realtime.intercept.RealtimeSpeaker;
import com.qidiangk.smart.aster.realtime.intercept.TurnContext;
import com.qidiangk.smart.aster.realtime.skill.utils.SkillConstants;
import com.qidiangk.smart.aster.realtime.skill.utils.SkillSupport;
import com.qidiangk.smart.aster.realtime.skill.dto.ActionDTO;
import com.qidiangk.smart.aster.realtime.skill.dto.http.HttpToolConfig;
import com.qidiangk.smart.resource.api.dto.SmsRequestSingleDTO;
import com.qidiangk.smart.resource.api.feign.SmsClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.text.StringSubstitutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Component;
import top.jpower.core.util.rsp.R;
import top.jpower.core.util.utils.Fc;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * 技能动作执行器：按 {@link ActionDTO#getType()} 分发执行七类动作（工具型与拦截器型技能共用的唯一动作实现源）
 * <br/>
 * 拦截器路径经 {@link #execute} 异步执行（含挂载点动作约束校验）；工具路径经 {@link #executeFromTool}
 * 同步执行并返回回传模型的 output（调用方已处业务线程池且模型在等待回调）；
 * 各挂载点按通话状态约束可执行的动作类型（见 {@link #ALLOWED_ACTIONS}）。
 *
 * @author mr.g
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SkillActionExecutor {

    /**
     * 各挂载点允许执行的动作类型：
     * 电话接通/模型回复前尚无播报链路，不能播放话术；电话结束时已无通话可挂断/转接
     */
    private static final Map<SkillHookPointEnum, Set<SkillActionTypeEnum>> ALLOWED_ACTIONS = Map.of(
            SkillHookPointEnum.ON_SESSION_START, EnumSet.of(SkillActionTypeEnum.HTTP, SkillActionTypeEnum.HANGUP,
                    SkillActionTypeEnum.TRANSFER, SkillActionTypeEnum.SMS, SkillActionTypeEnum.VARIABLE),

            SkillHookPointEnum.INTERCEPT_USER_TEXT, EnumSet.allOf(SkillActionTypeEnum.class),

            SkillHookPointEnum.BEFORE_TURN, EnumSet.of(SkillActionTypeEnum.HTTP, SkillActionTypeEnum.HANGUP,
                    SkillActionTypeEnum.TRANSFER, SkillActionTypeEnum.SMS, SkillActionTypeEnum.VARIABLE),

            SkillHookPointEnum.AFTER_TURN, EnumSet.allOf(SkillActionTypeEnum.class),

            SkillHookPointEnum.ON_SESSION_END, EnumSet.of(SkillActionTypeEnum.HTTP, SkillActionTypeEnum.SMS,
                    SkillActionTypeEnum.VARIABLE)
    );

    /** 纯动作工具执行成功后回传模型的提示（引导模型简短收尾，避免冗余复述动作内容） */
    private static final String TOOL_SUCCESS_OUTPUT =
            "{\"success\":true,\"message\":\"动作已执行成功，请结合通话上下文简短自然地收尾\"}";

    private final ThreadPoolTaskExecutor taskExecutor;
    private final SmsClient smsClient;

    /**
     * 拦截点是否应认领本轮（压制模型自动应答）：播报/终结类动作接管对话流须认领；
     * 纯旁路动作（查询/短信/写变量）放行模型正常应答
     */
    public static boolean shouldClaimTurn(ActionDTO action) {
        if (Fc.isNull(action) || Fc.isNull(action.getType())) {
            return false;
        }
        return switch (action.getType()) {
            // 固定话术/指令播报直接发声；挂机/转人工终结通话，均须独占声道
            case SAY, INSTRUCTION_SAY, HANGUP, TRANSFER -> true;
            // HTTP 代替AI回复时直接播报渲染内容，同样独占声道
            case HTTP -> Fc.notNull(action.getHttp()) && Boolean.TRUE.equals(action.getHttp().getReplaceAi())
                    && Fc.isNotBlank(action.getHttp().getContent());
            default -> false;
        };
    }

    /**
     * 异步执行动作（切换业务线程池，拦截器型技能路径）
     *
     * @param action    动作配置
     * @param context   会话上下文（占位符渲染与变量取值统一从其属性读取）
     * @param hookPoint 触发挂载点（动作合法性校验用）
     */
    public void execute(ActionDTO action, TurnContext context, SkillHookPointEnum hookPoint) {
        if (Fc.isNull(action) || Fc.isNull(action.getType())) {
            log.warn("[Skill] 技能动作配置为空, 跳过执行");
            return;
        }
        taskExecutor.execute(() -> {
            try {
                doExecute(action, null, context, hookPoint, false);
            } catch (Exception e) {
                log.warn("[Skill] 技能动作[{}]执行异常==>>{}", action.getType(), e.getMessage());
            }
        });
    }

    /**
     * 同步执行动作并返回回传模型的结果（工具型技能路径：调用方已处业务线程池，且模型在等待回调）
     * <br/>
     * 工具由模型自行判定调用时机，无挂载点概念，不做挂载点动作约束校验；各动作回传契约：
     * HTTP 回传三方响应体（配置代替AI回复时由系统直接播报并回传“已播报”提示）、SAY 由系统直接播报并回传“已播报”提示、
     * INSTRUCTION_SAY 回传播读指令交模型自然表达、短信/写变量回传成功与否、挂机/转人工为终结动作由系统接管声道并回传“已播报”提示
     *
     * @param action   动作配置
     * @param toolArgs 模型生成的工具入参（HTTP 透传三方调用、转人工取坐席组、短信填模板变量等）
     * @param context  会话上下文（占位符渲染与变量取值统一从其属性读取）
     * @return 回传模型的 output（无特定回传内容时兜底 {@link #TOOL_SUCCESS_OUTPUT}）
     */
    public String executeFromTool(ActionDTO action, JSONObject toolArgs, TurnContext context) {
        if (Fc.isNull(action) || Fc.isNull(action.getType())) {
            throw new IllegalStateException("技能动作配置为空");
        }
        String output = doExecute(action, toolArgs, context, null, true);
        // 动作无特定回传内容时给统一成功提示，引导模型简短收尾
        return Fc.notNull(output) ? output : TOOL_SUCCESS_OUTPUT;
    }

    /**
     * 动作执行唯一实现源（工具型与拦截器型技能共用），fromTool 区分两条路径的回传契约：
     * <br/>
     * 工具型（fromTool=true）回传真实结果驱动模型回复——INSTRUCTION_SAY 回传播读指令交模型自然表达，
     * 短信/写变量回传成功与否，HTTP 回传三方响应体（配置代替AI回复时由系统直接播报并回传“已播报”提示），
     * SAY 由系统直接播报并回传“已播报”提示，挂机/转人工终结动作由系统接管并回传“已播报”提示；
     * 拦截器型（fromTool=false）播报类由系统直接播放，返回值不参与回传。
     *
     * @param fromTool 是否工具型技能路径（true=回传结果驱动模型朗读/应答；false=拦截器型，系统自行执行播放）
     * @return 回传模型的 output（仅工具型路径使用，拦截器型路径返回值被忽略）
     */
    private String doExecute(ActionDTO action, JSONObject toolArgs, TurnContext context, SkillHookPointEnum hookPoint, boolean fromTool) {
        SkillActionTypeEnum type = action.getType();
        if (Fc.notNull(hookPoint)) {
            Set<SkillActionTypeEnum> allowed = ALLOWED_ACTIONS.get(hookPoint);
            if (Fc.isNull(allowed) || !allowed.contains(type)) {
                log.warn("[Skill] 挂载点[{}]不允许执行动作[{}], 已跳过", hookPoint, type);
                return null;
            }
        }
        log.info("[Skill] 执行技能动作[{}], 挂载点={}, 工具型={}, channel={}", type, hookPoint, fromTool, context.getChannelName());
        switch (type) {
            // HTTP：配置代替AI回复时由系统直接播报预设话术并回传“已播报”提示（两路径一致），未配置时回传三方响应体交模型组织答复
            case HTTP -> {
                return invokeHttp(action.getHttp(), toolArgs, context, hookPoint, fromTool);
            }
            // SAY：由系统直接播放话术并回传“已播报”提示（工具型/拦截器型一致）
            case SAY -> {
//                if (fromTool) {
//                    return verbatimSayOutput(action.getSay(), context);
//                }
                say(action.getSay(), context, hookPoint);
                return SkillConstants.REPLACED_AI_OUTPUT;
            }
            // INSTRUCTION_SAY：工具型回传播读指令交模型自然表达，拦截器型由系统直接播放
            case INSTRUCTION_SAY -> {
                if (fromTool) {
                    return instructionSayOutput(action.getInstruction(), context);
                }
                instruct(action.getInstruction(), context, hookPoint);
                return SkillConstants.REPLACED_AI_OUTPUT;
            }
            // 挂机为终结动作，声道由系统接管（播报结束语或直接挂断），回传已播报提示抑制模型自动收尾
            case HANGUP -> {
                return hangup(action.getHangup(), context, hookPoint);
            }
            case TRANSFER -> {
                return transfer(action.getTransfer(), toolArgs, context, hookPoint);
            }
            // 短信/写变量：回传真实执行结果，供模型告知用户状态或后续引用
            case SMS -> {
                return sendSms(action.getSms(), toolArgs, context);
            }
            case VARIABLE -> {
                return writeVariables(action.getVariable(), toolArgs, context);
            }
            default -> log.warn("[Skill] 未知动作类型[{}], 已跳过", type);
        }
        return null;
    }

    // ─────────────────────────── 各动作实现 ───────────────────────────

    /**
     * 三方接口调用（HTTP 动作唯一执行实现，工具型/拦截器型技能共用）：
     * 模型入参透传 + 上下文参数注入 → 执行 → 响应变量写入会话属性 → 配置代替AI回复时由系统直接播报预设话术
     * <br/>
     * 代替AI回复（replaceAi）时预设话术用响应变量渲染后由系统直接播报（AFTER_TURN 队列化），回传“已播报”提示抑制模型重复应答；
     * 未配置代替AI回复时回传三方响应体，交模型组织自然答复。
     *
     * @param http      三方接口配置
     * @param toolArgs  模型生成的工具入参（工具路径透传三方；拦截器路径传 null，从空参数开始）
     * @param context   会话上下文（占位符渲染与变量取值统一从其属性读取）
     * @param hookPoint 触发挂载点（AFTER_TURN 时代替AI播报使用队列化模式）
     * @param fromTool  是否工具型技能路径（true=代替AI回复回传播读指令交模型朗读；false=拦截器型，系统直接播报）
     * @return 回传模型的 output：默认三方响应体；代替AI回复时返回已播报提示
     */
    private String invokeHttp(ActionDTO.Http http, JSONObject toolArgs, TurnContext context, SkillHookPointEnum hookPoint, boolean fromTool) {
        if (Fc.isNull(http) || Fc.isBlank(http.getUrl())) {
            // 配置缺失直接失败：工具路径模型在等待回调，拦截器路径由 execute 捕获降级为告警
            throw new IllegalStateException("HTTP 动作未配置接口地址");
        }
        // 参数起点：工具路径以模型入参为底；拦截器路径无模型参与，从空参数开始
        JSONObject params = Fc.notNull(toolArgs) ? new JSONObject(toolArgs) : new JSONObject();
        // 上下文参数注入：占位符以会话变量渲染；模型已传非空同名参数时优先模型值
        Map<String, String> contextParams = http.getContextParams();
        if (Fc.notNull(contextParams) && !contextParams.isEmpty()) {
            Map<String, Object> variables = SkillSupport.mergedVariables(context);
            contextParams.forEach((paramName, template) -> {
                if (Fc.isNotBlank(params.getStr(paramName))) {
                    return;
                }
                String resolved = StringSubstitutor.replace(template, variables);
                if (Fc.isNotBlank(resolved)) {
                    params.set(paramName, resolved);
                }
            });
        }
        String body = invoke(http, params, context);
        log.info("[Skill] HTTP 动作调用完成, url={}", http.getUrl());
        // 响应变量映射写入会话属性（供后续技能条件/动作引用）
        Map<String, Object> extracted = SkillSupport.extractVariables(body, http.getVariables());
        extracted.forEach(context::attr);
        // 代替AI回复：预设话术用响应变量渲染后由系统直接播报
        if (Boolean.TRUE.equals(http.getReplaceAi()) && Fc.isNotBlank(http.getContent())) {
            String rendered = StringSubstitutor.replace(http.getContent(), SkillSupport.mergedVariables(context));
            // 工具型：与 SAY 一致，把预设话术包装成逐字朗读指令回传，交模型单轮朗读，提升对话流畅性（不依赖播报句柄）
//            if (fromTool) {
//                return verbatimReadOutput(rendered);
//            }
            // 由系统直接播报（AFTER_TURN 队列化），回传“已播报”提示抑制模型重复应答
            RealtimeSpeaker speaker = context.getSpeaker();
            if (Fc.notNull(speaker)) {
                // AFTER_TURN 顺延型：队列化播报，等模型音频播完再接续
                if (SkillHookPointEnum.AFTER_TURN == hookPoint) {
                    speaker.speakQueued(rendered);
                } else {
                    speaker.speak(rendered);
                }
                return SkillConstants.REPLACED_AI_OUTPUT;
            }
            // 播报句柄未就绪：退化为响应透传，由模型兜底应答
            log.warn("[Skill] HTTP 动作代替AI播报失败: 播报句柄未就绪, channel={}", context.getChannelName());
        }
        // 默认透传原始响应，模型自行解读
        return body;
    }

    /** 按配置执行 HTTP 调用：GET 挂查询串；POST 支持 FORM/JSON/RAW；请求头值支持 ${变量} 占位符渲染 */
    private String invoke(HttpToolConfig config, JSONObject params, TurnContext context) {
        HttpRequest httpRequest = HttpToolConfig.Method.POST == config.getMethod()
                ? HttpUtil.createPost(config.getUrl())
                : HttpUtil.createGet(config.getUrl());
        httpRequest.timeout(config.getTimeoutMs());
        Map<String, String> headers = config.getHeaders();
        if (Fc.notNull(headers) && !headers.isEmpty()) {
            // 请求头值以会话上下文变量渲染 ${} 占位符（如 Authorization/签名头动态取值），与 contextParams 共用同一变量视图
            Map<String, Object> variables = SkillSupport.mergedVariables(context);
            headers.forEach((name, template) -> {
                String resolved = StringSubstitutor.replace(template, variables);
                if (Fc.isNotBlank(resolved)) {
                    httpRequest.header(name, resolved);
                }
            });
        }
        if (HttpToolConfig.Method.GET == config.getMethod() || HttpToolConfig.BodyType.FORM == config.getBodyType()) {
            params.forEach((key, value) -> httpRequest.form(key, value));
        } else {
            httpRequest.body(params.toString());
        }
        return httpRequest.execute().body();
    }

    /**
     * 挂机：播报结束语后挂断（结束语为空直接挂断）。
     * <br/>
     * 终结动作，声道由系统接管，恒回传“已播报”提示抑制模型自动收尾；控制句柄未就绪时返回 null 交模型兜底。
     * AFTER_TURN 走队列化挂机（等模型音频播完再执行），其余挂载点立即抢断。
     *
     * @return 回传模型的 output：正常挂机为 {@link SkillConstants#REPLACED_AI_OUTPUT}，句柄未就绪为 null
     */
    private String hangup(ActionDTO.Hangup hangup, TurnContext context, SkillHookPointEnum hookPoint) {
        RealtimeCallControl control = context.getCallControl();
        if (Fc.isNull(control)) {
            log.warn("[Skill] HANGUP 动作执行失败: 通话控制句柄未就绪, channel={}", context.getChannelName());
            return null;
        }
        String message = Fc.isNull(hangup) ? null : SkillSupport.render(hangup.getMessage(), context);
        // AFTER_TURN 顺延型：等模型音频播完后再执行挂机序列
        if (SkillHookPointEnum.AFTER_TURN == hookPoint) {
            control.hangupQueued(message);
        } else {
            control.hangup(message);
        }
        return SkillConstants.REPLACED_AI_OUTPUT;
    }

    /**
     * 转人工：坐席组取值优先级 = 模型工具入参 seatName > 动作配置 seatName，均支持 ${} 占位符；
     * 可选配置转人工前播报（{@code beforeTransfer}），由会话先播报引导语再让出通道入队。
     * AFTER_TURN 挂载点使用队列化转接（等模型音频播完后再执行转接序列），其余挂载点立即抢断。
     *
     * @return 回传模型的 output：配置了播报时返回“已播报”提示抑制模型重复收尾，未配置播报时返回 null
     */
    private String transfer(ActionDTO.Transfer transfer, JSONObject toolArgs, TurnContext context, SkillHookPointEnum hookPoint) {
        RealtimeCallControl control = context.getCallControl();
        if (Fc.isNull(control)) {
            log.warn("[Skill] TRANSFER 动作执行失败: 通话控制句柄未就绪, channel={}", context.getChannelName());
            return null;
        }
        if (Fc.isNull(transfer)) {
            log.warn("[Skill] TRANSFER 动作未配置转接参数, 已跳过");
            return null;
        }
        String seat = transfer.getSeatName();
        if (Fc.isBlank(seat)) {
            log.warn("[Skill] TRANSFER 动作未配置坐席组, 已跳过, channel={}", context.getChannelName());
            return null;
        }
        int ringTime = Fc.toInt(transfer.getRingTime(), 10);
        // 解析转人工前播报配置（可选）
        String announceContent = null;
        boolean announceByInstruction = false;
        ActionDTO.Transfer.BeforeTransfer before = transfer.getBeforeTransfer();
        if (Fc.notNull(before) && Fc.isNotBlank(before.getContent())) {
            announceContent = SkillSupport.render(before.getContent(), context);
            announceByInstruction = SkillActionTypeEnum.INSTRUCTION_SAY == before.getMode();
        }
        // AFTER_TURN 顺延型：等待模型音频播完后再执行转接序列
        if (SkillHookPointEnum.AFTER_TURN == hookPoint) {
            control.transferQueued(seat, ringTime, announceContent, announceByInstruction);
        } else {
            control.transfer(seat, ringTime, announceContent, announceByInstruction);
        }
        return Fc.isNotBlank(announceContent) ? SkillConstants.REPLACED_AI_OUTPUT : null;
    }

    /**
     * 播放固定话术：原文朗读。
     * AFTER_TURN 挂载点使用队列化播报（等模型音频播完再接续），其余挂载点立即播报（抢断在途音频）。
     */
    private void say(ActionDTO.Say say, TurnContext context, SkillHookPointEnum hookPoint) {
        if (Fc.isNull(say) || Fc.isBlank(say.getContent())) {
            log.warn("[Skill] SAY 动作未配置播放内容, 已跳过");
            return;
        }

        String text = SkillSupport.render(say.getContent(), context);

        RealtimeSpeaker speaker = context.getSpeaker();
        if (Fc.isNull(speaker)) {
            log.warn("[Skill] 播报句柄未就绪, 跳过播报, channel={}, text={}", context.getChannelName(), text);
            return;
        }
        // AFTER_TURN 顺延型：队列化播报，等模型音频播完再接续
        if (SkillHookPointEnum.AFTER_TURN == hookPoint) {
            speaker.speakQueued(text);
        } else {
            speaker.speak(text);
        }
    }

    /**
     * 指令驱动播报：模型结合指令与上下文组织语言，不支持时退化为朗读原文。
     * AFTER_TURN 挂载点使用队列化播报，其余挂载点立即播报。
     */
    private void instruct(ActionDTO.Instruction instruction, TurnContext context, SkillHookPointEnum hookPoint) {
        if (Fc.isNull(instruction) || Fc.isBlank(instruction.getContent())) {
            log.warn("[Skill] INSTRUCTION_SAY 动作未配置指令内容, 已跳过");
            return;
        }
        RealtimeSpeaker speaker = context.getSpeaker();
        if (Fc.isNull(speaker)) {
            log.warn("[Skill] INSTRUCTION_SAY 动作执行失败: 播报句柄未就绪, channel={}", context.getChannelName());
            return;
        }
        String content = SkillSupport.render(instruction.getContent(), context);
        // AFTER_TURN 顺延型：队列化播报，等模型音频播完再接续
        if (SkillHookPointEnum.AFTER_TURN == hookPoint) {
            speaker.instructQueued(content, content);
        } else {
            speaker.instruct(content, content);
        }
    }

    /**
     * 工具型 SAY 回传：把固定话术包装成逐字朗读指令交模型朗读，保持对话自然连贯；内容为空时兜底成功提示。
     */
    private String verbatimSayOutput(ActionDTO.Say say, TurnContext context) {
        if (Fc.isNull(say) || Fc.isBlank(say.getContent())) {
            log.warn("[Skill] SAY 动作未配置播放内容, channel={}", context.getChannelName());
            return TOOL_SUCCESS_OUTPUT;
        }
        String text = SkillSupport.render(say.getContent(), context);
        return verbatimReadOutput(text);
    }

    /** 逐字朗读指令包装（工具型 SAY 与 HTTP 代替AI回复共用，统一预设话术回传口径，交模型单轮朗读） */
    private String verbatimReadOutput(String renderedText) {
        return "请一字不差地向用户朗读以下内容，不要改写、增删或作任何额外回应：" + renderedText;
    }

    /**
     * 工具型 INSTRUCTION_SAY 回传：把指令交模型结合上下文自然表达；内容为空时兜底成功提示。
     */
    private String instructionSayOutput(ActionDTO.Instruction instruction, TurnContext context) {
        if (Fc.isNull(instruction) || Fc.isBlank(instruction.getContent())) {
            log.warn("[Skill] INSTRUCTION_SAY 动作未配置指令内容, channel={}", context.getChannelName());
            return TOOL_SUCCESS_OUTPUT;
        }
        String content = SkillSupport.render(instruction.getContent(), context);
        return "请结合当前通话上下文，按以下要求自然地向用户表达，不要遗漏关键信息：" + content;
    }

    /**
     * 发送短信：手机号缺省时取会话变量 phone，占位符渲染后调用短信网关。
     * 模板参数以静态配置 templateParams（上下文渲染）打底，模型工具入参 toolArgs 覆盖同名键（模型优先）
     *
     * @return 回传模型的执行结果（成功/失败及原因），供模型在对话中据实告知用户短信状态
     */
    private String sendSms(ActionDTO.Sms sms, JSONObject toolArgs, TurnContext context) {
        if (Fc.isNull(sms) || Fc.isBlank(sms.getSmsCode())) {
            log.warn("[Skill] SMS 动作未配置短信编码, 已跳过");
            return smsOutput(false, "短信未正确配置，发送失败，请向用户致歉并继续对话");
        }
        String phone = SkillSupport.render(sms.getPhone(), context);
        if (Fc.isBlank(phone)) {
            // 手机号缺省时取会话固定变量 phone（会话建立期已注入上下文属性）
            phone = Fc.toStr(context.attr("phone"));
        }
        if (Fc.isBlank(phone) || !PhoneUtil.isMobile(phone)) {
            log.warn("[Skill] SMS 动作手机号无效, 已跳过, phone={}", phone);
            return smsOutput(false, "用户手机号无效或缺失，短信未发送，请先向用户核实手机号");
        }

        SmsRequestSingleDTO dto = new SmsRequestSingleDTO();
        dto.setCode(sms.getSmsCode());
        dto.setPhone(phone);
        Map<String, String> params = new HashMap<>();
        // ① 静态模板参数：占位符以会话变量渲染
        if (Fc.isNotEmpty(sms.getTemplateParams())) {
            sms.getTemplateParams().forEach((key, value) -> params.put(key, SkillSupport.render(value, context)));
        }
        // ② 模型入参覆盖同名键：模型从对话提取的动态值优先于静态模板
        if (Fc.notNull(toolArgs)) {
            toolArgs.forEach((key, value) -> {
                if (Fc.notNull(value)) {
                    params.put(key, Fc.toStr(value));
                }
            });
        }
        if (!params.isEmpty()) {
            dto.setMap(params);
        }
        R<Boolean> result = smsClient.sendSingle(dto);
        if (Fc.isNull(result) || !result.isStatus() || !Boolean.TRUE.equals(result.getData())) {
            log.warn("[Skill] SMS 动作发送失败, smsCode={}, phone={}", sms.getSmsCode(), phone);
            return smsOutput(false, "短信发送失败，请向用户说明情况并致歉");
        }
        log.info("[Skill] SMS 动作发送成功, smsCode={}, phone={}", sms.getSmsCode(), phone);
        return smsOutput(true, "短信已成功发送至用户手机，请告知用户注意查收");
    }

    /** 短信执行结果回传：success 标志 + 引导模型据实告知用户的话术提示 */
    private String smsOutput(boolean success, String message) {
        return new JSONObject().set("success", success).set("message", message).toString();
    }

    /**
     * 写入变量（跨轮次共享，供后续技能条件/动作引用）：
     * 静态变量列表渲染后写入 + 模型工具入参 toolArgs 写入（工具型技能路径；拦截器路径 toolArgs 为 null 不受影响）
     *
     * @return 回传模型的执行结果（已写入的变量键值），供模型在后续对话中引用
     */
    private String writeVariables(ActionDTO.Variable variable, JSONObject toolArgs, TurnContext context) {
        Map<String, Object> written = new LinkedHashMap<>();
        if (Fc.notNull(variable) && Fc.isNotEmpty(variable.getVariables())) {
            for (ActionDTO.Variable.Val val : variable.getVariables()) {
                if (Fc.isBlank(val.getName())) {
                    continue;
                }
                String rendered = SkillSupport.render(val.getValue(), context);
                context.attr(val.getName(), rendered);
                written.put(val.getName(), rendered);
            }
        }
        // 模型工具入参写入会话属性（模型从对话提取的动态变量值，工具型技能路径专属）
        if (Fc.notNull(toolArgs)) {
            toolArgs.forEach((key, value) -> {
                if (Fc.notNull(value)) {
                    context.attr(key, Fc.toStr(value));
                    written.put(key, Fc.toStr(value));
                }
            });
        }
        return new JSONObject()
                .set("success", true)
                .set("message", written.isEmpty() ? "未写入任何变量，请正常继续对话" : "已记录以下信息，请在后续对话中按需引用")
                .set("variables", written)
                .toString();
    }

}
