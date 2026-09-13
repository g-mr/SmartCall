package com.qidiangk.smart.aster.realtime.skill.dto;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.qidiangk.smart.aster.constants.OrAndEnum;
import com.qidiangk.smart.aster.constants.SkillRuleTypeEnum;
import com.qidiangk.smart.common.validated.InEnum;
import com.qidiangk.smart.common.validated.group.Validation;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 规则
 *
 * @author mr.g
 * @date 2026/9/1 16:17
 */
@Data
@Schema(description = "规则")
public class RuleDTO {

    /**
     * 规则逻辑
     * <br/>
     * or、and
     **/
    @Schema(description = "规则逻辑（or、and）")
    @NotNull(groups = {Validation.Create.class, Validation.Update.class}, message = "规则逻辑不能为空")
    @InEnum(groups = {Validation.Create.class, Validation.Update.class}, value = OrAndEnum.class)
    private OrAndEnum logic;

    /**
     * 规则
     **/
    @Schema(description = "规则列表")
    @Valid
    private List<Rule> rules;

    /**
     * 规则父类
     * <br/>
     * 按 type 属性多态反序列化到对应子类（visible 保留 type 字段值供校验与条件引擎分发）
     **/
    @Data
    @Schema(description = "规则父类")
    @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.PROPERTY, property = "type", visible = true)
    @JsonSubTypes({
            @JsonSubTypes.Type(value = Model.class, name = "MODEL"),
            @JsonSubTypes.Type(value = KeyWord.class, name = "KEYWORD"),
            @JsonSubTypes.Type(value = TurnCount.class, name = "ROUND"),
            @JsonSubTypes.Type(value = CallDuration.class, name = "DURATION"),
            @JsonSubTypes.Type(value = Time.class, name = "TIME"),
            @JsonSubTypes.Type(value = Variable.class, name = "VARIABLE")
    })
    public static class Rule{
        /**
         * 规则类型
         * <br/>
         * 模型理解、关键词、交互轮次、通话时长、当前时间、变量判断
         **/
        @Schema(description = "规则类型（模型理解、关键词、交互轮次、通话时长、当前时间、变量判断）")
        @NotNull(groups = {Validation.Create.class, Validation.Update.class}, message = "规则类型不能为空")
        @InEnum(groups = {Validation.Create.class, Validation.Update.class}, value = SkillRuleTypeEnum.class)
        private SkillRuleTypeEnum type;
    }

    /**
     * 模型理解
     **/
    @Data
    @EqualsAndHashCode(callSuper = true)
    @Schema(description = "模型理解")
    public static class Model extends Rule {
        /**
         * 提示词
         **/
        @Schema(description = "提示词")
        @NotBlank(groups = {Validation.Create.class, Validation.Update.class}, message = "提示词不能为空")
        private String prompt;

    }

    /**
     * 关键词
     **/
    @Data
    @EqualsAndHashCode(callSuper = true)
    @Schema(description = "关键词")
    public static class KeyWord extends Rule {
        /**
         * 识别角色
         * <br/>
         * user=用户说话、ai=AI说话
         **/
        @Schema(description = "识别角色（user=用户说话、ai=AI说话）")
        @NotEmpty(groups = {Validation.Create.class, Validation.Update.class}, message = "识别角色不能为空")
        private List<String> role;

        /**
         * 匹配方式
         * <br/>
         * 1=包含、2=精准、0=正则
         **/
        @Schema(description = "匹配方式（1=包含、2=精准、0=正则）")
        @NotNull(groups = {Validation.Create.class, Validation.Update.class}, message = "匹配方式不能为空")
        private Integer matchType;

        /**
         * 关键词
         **/
        @Schema(description = "关键词")
        private List<String> keyword;

        /**
         * 正则表达式
         **/
        @Schema(description = "正则表达式")
        private String regex;
    }


    /**
     * 通话时长
     **/
    @Data
    @EqualsAndHashCode(callSuper = true)
    @Schema(description = "通话时长")
    public static class CallDuration extends Rule {
        /**
         * 最小通话时长 （分钟）
         **/
        @Schema(description = "最小通话时长（分钟）")
        @NotNull(groups = {Validation.Create.class, Validation.Update.class}, message = "最小通话时长不能为空")
        private Integer min;

        /**
         * 最大通话时长 （分钟）
         **/
        @Schema(description = "最大通话时长（分钟）")
        private Integer max;
    }

    /**
     * 交互轮次
     **/
    @Data
    @EqualsAndHashCode(callSuper = true)
    @Schema(description = "交互轮次")
    public static class TurnCount extends Rule {

        @Schema(description = "轮次列表")
        @NotEmpty(groups = {Validation.Create.class, Validation.Update.class}, message = "轮次列表不能为空")
        private List<Turn> turns;

        @Data
        @Schema(description = "轮次")
        public static class Turn {
            /**
             * 最小轮次
             **/
            @Schema(description = "最小轮次")
            @NotNull(groups = {Validation.Create.class, Validation.Update.class}, message = "最小轮次不能为空")
            private Integer min;

            /**
             * 最大轮次
             **/
            @Schema(description = "最大轮次")
            private Integer max;
        }

    }

    /**
     * 当前时间
     **/
    @Data
    @EqualsAndHashCode(callSuper = true)
    @Schema(description = "当前时间")
    public static class Time extends Rule {

        @Schema(description = "时间列表")
        @NotEmpty(groups = {Validation.Create.class, Validation.Update.class}, message = "时间列表不能为空")
        private List<TimeSlot> timeSlots;

        @Data
        @Schema(description = "时间槽")
        public static class TimeSlot {
            /**
             * 开始时间（HH:mm 或 HH:mm:ss，闭区间）
             **/
            @Schema(description = "开始时间（HH:mm 或 HH:mm:ss，闭区间）")
            @NotBlank(groups = {Validation.Create.class, Validation.Update.class}, message = "开始时间不能为空")
            private String start;

            /**
             * 结束时间（HH:mm 或 HH:mm:ss，闭区间；start 大于 end 时视为跨零点区间）
             **/
            @Schema(description = "结束时间（HH:mm 或 HH:mm:ss，闭区间；start 大于 end 时视为跨零点区间）")
            @NotBlank(groups = {Validation.Create.class, Validation.Update.class}, message = "结束时间不能为空")
            private String end;
        }

    }

    /**
     * 变量判断
     **/
    @Data
    @EqualsAndHashCode(callSuper = true)
    @Schema(description = "变量判断")
    public static class Variable extends Rule {

        /**
         * 变量逻辑
         * <br/>
         * or、and
         **/
        @Schema(description = "变量逻辑（or、and）")
        @NotNull(groups = {Validation.Create.class, Validation.Update.class}, message = "规则逻辑不能为空")
        @InEnum(groups = {Validation.Create.class, Validation.Update.class}, value = OrAndEnum.class)
        private OrAndEnum logic;

        /**
         * 变量条件
         **/
        @Schema(description = "变量条件列表")
        private List<Condition> conditions;


        @Data
        @EqualsAndHashCode(callSuper = true)
        @Schema(description = "变量条件")
        @JsonTypeInfo(use = JsonTypeInfo.Id.NONE)
        public static class Condition extends Variable {
            /**
             * 变量名
             **/
            @Schema(description = "变量名")
            @NotBlank(groups = {Validation.Create.class, Validation.Update.class}, message = "变量名不能为空")
            private String variableName;

            /**
             * 操作符
             * <br/>
             * =:等于、!=:不等于、>:大于、>=:大于等于、<:小于、<=:小于等于、exist:存在、not exist:不存在
             **/
            @Schema(description = "操作符（=:等于、!=:不等于、>:大于、>=:大于等于、<:小于、<=:小于等于、exist:存在、not exist:不存在）")
            @NotBlank(groups = {Validation.Create.class, Validation.Update.class}, message = "操作符不能为空")
            private String operator;

            /**
             * 变量值
             **/
            @Schema(description = "变量值")
            @NotBlank(groups = {Validation.Create.class, Validation.Update.class}, message = "变量值不能为空")
            private String variableValue;
        }

    }
}
