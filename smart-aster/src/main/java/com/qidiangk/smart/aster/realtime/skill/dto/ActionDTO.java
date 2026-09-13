package com.qidiangk.smart.aster.realtime.skill.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.qidiangk.smart.aster.constants.JsonSchemaTypeEnum;
import com.qidiangk.smart.aster.constants.SkillActionTypeEnum;
import com.qidiangk.smart.aster.realtime.skill.dto.http.HttpToolConfig;
import com.qidiangk.smart.common.validated.InEnum;
import com.qidiangk.smart.common.validated.group.Validation;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 执行内容
 *
 * @author mr.g
 * @date 2026/9/1 16:17
 */
@Data
@Schema(description = "执行内容")
public class ActionDTO {

    /**
     * 执行动作类型
     * <br/>
     * 三方接口调用、挂机、转人工、播放固定话术、指令驱动播报、发送短信、写入变量
     **/
    @Schema(description = "执行动作类型")
    @NotNull(message = "执行动作类型 不可为空")
    @InEnum(groups = {Validation.Create.class, Validation.Update.class}, value = SkillActionTypeEnum.class)
    private SkillActionTypeEnum type;

    /**
     * 模型入参结构（下发模型的 parameters JSON Schema，所有动作类型统一使用）
     * <br/>
     * 配置本字段即作为工具参数下发模型并在执行前校验；执行时按“模型入参优先于静态/上下文配置”透传给对应动作消费
     **/
    @Schema(description = "模型入参结构（parameters JSON Schema，所有动作类型统一使用）")
    @Valid
    private Parameters parameters = new Parameters();

    /**
     * 模型入参结构（Function Calling parameters JSON Schema 子集）
     * <br/>
     * type 固定 object，properties 逐个定义参数结构，required 声明必填参数名；
     * 由 {@code DynamicFunctionHandler} 转换为下发模型的 Schema，并由 {@code SkillParamValidator} 据此校验模型入参
     **/
    @Data
    @Schema(description = "模型入参结构（parameters JSON Schema）")
    public static class Parameters {

        /**
         * Schema 类型（Function Calling 参数结构固定为 object）
         **/
        @Schema(description = "Schema 类型（Function Calling 参数结构固定为 object）")
        private JsonSchemaTypeEnum type = JsonSchemaTypeEnum.OBJECT;

        /**
         * 参数定义（key=参数名，value=参数结构）
         **/
        @Schema(description = "参数定义（key=参数名，value=参数结构）")
        private Map<String, Property> properties = new LinkedHashMap<>();

        /**
         * 必填参数名列表（须为 properties 中已定义的参数名）
         **/
        @JsonInclude(JsonInclude.Include.NON_EMPTY)
        @Schema(description = "必填参数名列表（须为 properties 中已定义的参数名）")
        private List<String> required = new ArrayList<>();

        /**
         * properties 兜底空对象：保证下发模型的 Schema 恒定含 properties 键（未配置参数时为 {}）
         **/
        public Map<String, Property> getProperties() {
            return properties != null ? properties : Collections.emptyMap();
        }

        /**
         * 单个参数结构（对应 JSON Schema properties 的一项）
         **/
        @Data
        @JsonInclude(JsonInclude.Include.NON_EMPTY)
        @Schema(description = "参数结构")
        public static class Property {

            /**
             * 参数类型
             **/
            @Schema(description = "参数类型（string/integer/number/boolean/array/object）")
            private JsonSchemaTypeEnum type;

            /**
             * 参数说明（供模型理解语义后正确填值）
             **/
            @Schema(description = "参数说明（供模型理解语义后正确填值）")
            private String description;

            /**
             * 枚举可选值（限制模型取值范围，为空则不限制）
             * <br/>
             * JSON 键名为 enum（Java 保留字，故字段以 enumValues 承载并经 @JsonProperty 映射）
             **/
            @JsonProperty("enum")
            @Schema(description = "枚举可选值（限制模型取值范围，为空则不限制）")
            private List<Object> enumValues;
        }
    }

    /**
     * 三方接口
     **/
    @Schema(description = "三方接口")
    @Valid
    private Http http;

    @Data
    @EqualsAndHashCode(callSuper = true)
    @Schema(description = "三方接口")
    public static class Http extends HttpToolConfig {

        /**
         * 是否代替AI回复
         **/
        @Schema(description = "是否代替AI回复")
        @NotNull(groups = {Validation.Create.class, Validation.Update.class}, message = "是否代替AI回复 不可为空")
        private Boolean replaceAi;

        /**
         * 回复内容，支持使用接口返回的变量
         **/
        @Schema(description = "回复内容，支持使用接口返回的变量")
        private String content;

        /**
         * 变量列表
         * <br/>
         * key是变量名称，value是接口返回的映射路径
         **/
        @Schema(description = "变量列表（key是变量名称，value是接口返回的映射路径）")
        private Map<String, Object> variables = new LinkedHashMap<>();
    }

    /**
     * 挂机
     **/
    @Schema(description = "挂机")
    private Hangup hangup;

    @Data
    @Schema(description = "挂机")
    public static class Hangup {

        /**
         * 结束语
         **/
        @Schema(description = "结束语")
        private String message;

    }

    /**
     * 转人工
     **/
    @Schema(description = "转人工")
    @Valid
    private Transfer transfer;

    @Data
    @Schema(description = "转人工")
    public static class Transfer {

        /**
         * 转接坐席组（静态配置，支持 ${} 占位符；工具型技能模型入参 seatName 优先）
         **/
        @Schema(description = "转接坐席组")
        @NotBlank(groups = {Validation.Create.class, Validation.Update.class}, message = "转接坐席组 不可为空")
        private String seatName;

        @Schema(description = "振铃时长（秒），默认10秒")
        private Integer ringTime = 10;

        /**
         * 转人工前播报（可选）：配置后先播报引导语让用户感知正在转接，播完再入队；
         * 未配置或内容为空时保持原有行为（不额外播报，直接转接）
         **/
        @Schema(description = "转人工前播报（可选，未配置时直接转接不播报）")
        @Valid
        private BeforeTransfer beforeTransfer;

        /**
         * 转人工前播报配置（两种模式由 {@code mode} 区分）
         **/
        @Data
        @Schema(description = "转人工前播报")
        public static class BeforeTransfer {

            /**
             * 播报模式：
             * SAY=固定话术（原文朗读给用户）；INSTRUCTION_SAY=指令驱动（作为系统指令注入模型，由模型结合上下文生成自然引导语）
             **/
            @Schema(description = "播报模式（SAY=固定话术原文朗读，INSTRUCTION_SAY=指令驱动模型生成引导语）")
            private SkillActionTypeEnum mode = SkillActionTypeEnum.SAY;

            /**
             * 播报内容（固定话术文本，或驱动模型生成引导语的系统指令），支持 ${} 占位符渲染
             **/
            @Schema(description = "播报内容（固定话术文本或驱动指令），支持 ${} 占位符")
            @NotBlank(groups = {Validation.Create.class, Validation.Update.class}, message = "播报内容 不可为空")
            private String content;

        }

    }

    /**
     * 发送短信
     **/
    @Schema(description = "发送短信")
    private Sms sms;

    @Data
    @Schema(description = "发送短信")
    public static class Sms {

        @Schema(description = "短信编码")
        @NotBlank(groups = {Validation.Create.class, Validation.Update.class}, message = "短信编码 不可为空")
        private String smsCode;

        @Schema(description = "手机号码")
        @NotBlank(groups = {Validation.Create.class, Validation.Update.class}, message = "手机号码 不可为空")
        private String phone;

        /**
         * 短信模板静态参数（占位符以会话变量渲染；工具型技能模型入参同名键优先覆盖）
         **/
        @Schema(description = "短信模板静态参数（占位符以会话变量渲染；模型入参同名键优先覆盖）")
        private Map<String, String> templateParams;

    }

    /**
     * 播放固定话术
     **/
    @Schema(description = "播放固定话术")
    @Valid
    private Say say;

    @Data
    @Schema(description = "播放固定话术")
    public static class Say {

        /**
         * 播放内容
         **/
        @Schema(description = "播放内容")
        @NotBlank(groups = {Validation.Create.class, Validation.Update.class}, message = "播放内容 不可为空")
        private String content;

    }

    /**
     * 指令驱动播报
     **/
    @Schema(description = "指令驱动播报")
    @Valid
    private Instruction instruction;

    @Data
    @Schema(description = "指令驱动播报")
    public static class Instruction {

        /**
         * 指令内容
         **/
        @Schema(description = "指令内容")
        @NotBlank(groups = {Validation.Create.class, Validation.Update.class}, message = "指令内容 不可为空")
        private String content;

    }

    /**
     * 写入变量
     **/
    @Schema(description = "写入变量")
    @Valid
    private Variable Variable;

    @Data
    @Schema(description = "写入变量")
    public static class Variable {

        /**
         * 变量列表
         **/
        @Schema(description = "变量列表")
        @Valid
        @NotEmpty(groups = {Validation.Create.class, Validation.Update.class}, message = "变量列表 不可为空")
        private List<Val> variables;

        @Data
        @Schema(description = "变量")
        public static class Val {
            /**
             * 变量名
             **/
            @Schema(description = "变量名")
            @NotBlank(groups = {Validation.Create.class, Validation.Update.class}, message = "变量名 不可为空")
            private String name;
            /**
             * 变量值
             **/
            @Schema(description = "变量值")
            @NotBlank(groups = {Validation.Create.class, Validation.Update.class}, message = "变量值 不可为空")
            private String value;
        }

    }

}
