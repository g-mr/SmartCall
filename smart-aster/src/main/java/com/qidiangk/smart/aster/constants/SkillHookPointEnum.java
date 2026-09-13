package com.qidiangk.smart.aster.constants;

import com.fasterxml.jackson.annotation.JsonValue;
import com.mybatisflex.annotation.EnumValue;
import com.qidiangk.smart.common.enums.ArrayValuable;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 链路技能挂载点
 *
 * @author mr.g
 */
@Getter
@AllArgsConstructor
public enum SkillHookPointEnum implements ArrayValuable<SkillHookPointEnum> {

    ON_SESSION_START("onSessionStart", "电话接通"),
    INTERCEPT_USER_TEXT("interceptUserText", "用户说完"),
    BEFORE_TURN("beforeTurn", "模型回复前"),
    AFTER_TURN("afterTurn", "模型回复后"),
    ON_SESSION_END("onSessionEnd", "电话结束");

    @EnumValue
    @JsonValue
    private final String value;
    private final String name;

    @Override
    public SkillHookPointEnum[] array() {
        return values();
    }
}
