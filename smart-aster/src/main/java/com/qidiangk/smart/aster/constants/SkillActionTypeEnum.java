package com.qidiangk.smart.aster.constants;

import com.fasterxml.jackson.annotation.JsonValue;
import com.mybatisflex.annotation.EnumValue;
import com.qidiangk.smart.common.enums.ArrayValuable;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 执行类型
 *
 * @author mr.g
 */
@Getter
@AllArgsConstructor
public enum SkillActionTypeEnum implements ArrayValuable<SkillActionTypeEnum> {

    HTTP("HTTP", "三方接口调用"),
    HANGUP("HANGUP", "挂机"),
    TRANSFER("TRANSFER", "转人工"),
    SAY("SAY", "播放固定话术"),
    INSTRUCTION_SAY("INSTRUCTION_SAY", "指令驱动播报"),
    SMS("SMS", "发送短信"),
    VARIABLE("VARIABLE", "写入变量");

    @EnumValue
    @JsonValue
    private final String value;
    private final String name;

    @Override
    public SkillActionTypeEnum[] array() {
        return values();
    }
}
