package com.qidiangk.smart.aster.realtime.skill.utils;

/**
 * 数据库驱动型技能编排常量
 *
 * @author mr.g
 */
public interface SkillConstants {

    /** TurnContext.attributes 键：通话开始时间戳（ms），会话创建时由框架注入 */
    String ATTR_CALL_START_MS = "skill:callStartMs";

    /** TurnContext.attributes 键：本通电话已执行的转人工次数（每次回切后累加，供技能规则与观测使用） */
    String ATTR_TRANSFER_COUNT = "skill:transferCount";

    // ─────────────── 转人工：Queue() 应用参数（由 AGI 直接执行，无需任何转接拨号计划） ───────────────

    /** Asterisk 排队应用名 */
    String QUEUE_APP = "Queue";

    /**
     * 排队应用选项：
     * c=坐席挂断后返回调用方（回切 AI 客服的前提，缺省则整通电话随之挂断）；
     * n=排队超时不再重试，立即返回调用方
     */
    String QUEUE_OPTIONS = "cn";

    /** 排队应用占位参数（URL 与 announceoverride 均不使用，须占位以对齐 timeout 参数位置） */
    String QUEUE_ARG_UNUSED = "";

    // ─────────────── 转人工：直呼分机 Dial() 应用参数（外部指定坐席分机，不经队列，由 AGI 直接执行） ───────────────

    /** Asterisk 拨号应用名 */
    String DIAL_APP = "Dial";

    /** 直呼分机的 PJSIP 端点前缀（拼成 PJSIP/{attendEndpointId}） */
    String DIAL_TARGET_PREFIX = "PJSIP/";

    /**
     * 拨号应用选项：g=被叫（坐席）挂断后主叫回到调用方（{@code EXEC Dial} 返回），
     * 是转接结束后回切 AI 客服的前提；缺省则坐席挂断会连带挂断主叫。
     */
    String DIAL_OPTIONS = "g";

    /** 直呼分机结果状态变量：ANSWER=坐席接听，BUSY/NOANSWER/CHANUNAVAIL/CONGESTION 等为未接通 */
    String VAR_DIAL_STATUS = "DIALSTATUS";

    /** {@code DIALSTATUS} 表示坐席已接听的取值 */
    String DIAL_STATUS_ANSWER = "ANSWER";

    // ─────────────── 转人工：Queue() 完成后写入的通道变量 ───────────────

    /** 排队结果状态：TIMEOUT/FULL/JOINEMPTY/LEAVEEMPTY/JOINUNAVAIL/LEAVEUNAVAIL/CONTINUE/WITHDRAW（仅用于观测） */
    String VAR_QUEUE_STATUS = "QUEUESTATUS";

    /** 未被坐席接听时为 TRUE，接听为 FALSE；未入队（队列不存在/入队条件不满足）时不写入 */
    String VAR_ABANDONED = "ABANDONED";

    /** 呼叫者与坐席的通话时长（秒），从未接通为 0 */
    String VAR_ANSWERED_TIME = "ANSWEREDTIME";

    /** 接通坐席前的排队等待时长（秒） */
    String VAR_QUEUE_WAIT = "QUEUEWAIT";

    // ─────────────── 转人工：回切 AI 客服的播报 ───────────────

    /**
     * 工具可用性提醒（附加在回切指令末尾）：
     * <br/>
     * 回切后模型连接是全新 WebSocket，会话历史被清空；实测发现模型在此语境下
     * 容易只"口头承诺"转人工/挂机而不调用工具。此处以泛化表述追加强制指令，
     * 避免硬编码具体工具名（工具编码由数据库 {@code skill.getSkillCode()} 决定）
     */
    String TOOL_REMINDER_SUFFIX = "【重要】你依然拥有全部工具能力；"
            + "当用户明确表达对应意图时，必须真正调用相应工具执行动作，禁止只口头承诺而不触发工具调用。";

    /** 回切指令：转接失败（无空闲坐席/坐席未接听/排队超时），由模型结合上下文生成安抚话术 */
    String RESUME_INSTRUCTION_UNANSWERED = "系统提示：刚才尝试为用户转接人工坐席但未能接通（坐席繁忙或无人接听），"
            + "通话已回到你这里。请简短向用户说明并主动继续为其解决问题，不超过两句话。"
            + TOOL_REMINDER_SUFFIX;

    /** 回切兜底话术：转接失败（模型不支持指令驱动播报时原文朗读） */
    String RESUME_TEXT_UNANSWERED = "非常抱歉，当前人工坐席繁忙未能接通，我继续为您服务。";

    /** 回切指令：转接成功且坐席已结束通话，由模型结合上下文生成承接话术 */
    String RESUME_INSTRUCTION_ANSWERED = "系统提示：用户刚才已与人工坐席通话，坐席已挂断，通话重新回到你这里。"
            + "请简短确认用户的问题是否已解决，未解决则继续为其提供服务，不超过两句话。"
            + TOOL_REMINDER_SUFFIX;

    /** 回切兜底话术：转接成功（模型不支持指令驱动播报时原文朗读） */
    String RESUME_TEXT_ANSWERED = "人工坐席的通话已结束，我继续为您服务，请问还有什么可以帮您？";

    /** 工具结果已由系统直接播报时回传模型的提示（避免模型重复答复） */
    String REPLACED_AI_OUTPUT = "{\"message\":\"该工具结果已由系统直接播报给用户，请勿重复答复\"}";

    // ─────────────── 技能播报时序控制 ───────────────

    /**
     * MODEL 规则异步判定期间的音频保持窗口（ms）：
     * interceptUserText 检测到 MODEL 规则时请求保持，窗口内模型音频缓冲不投喂；
     * 判定命中则丢弃缓冲直接播技能音频（避免"先播后断"），超时/未命中则释放缓冲正常播放。
     * 取值须覆盖 LLM 判定器典型耗时（1~3s），过长会增加用户感知延迟。
     */
    long MODEL_RULE_HOLD_MS = 2_000L;
}
