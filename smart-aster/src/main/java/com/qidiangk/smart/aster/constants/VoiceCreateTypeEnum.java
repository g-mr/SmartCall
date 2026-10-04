package com.qidiangk.smart.aster.constants;

import lombok.AllArgsConstructor;
import lombok.Getter;
import top.jpower.core.util.utils.Fc;

/**
 * 音色创建类型 字典：VOICE_CREATE_TYPE
 *
 * @author mr.g
 */
@Getter
@AllArgsConstructor
public enum VoiceCreateTypeEnum {

    /**
     * 模型内置音色：前端直接传入 voiceId，无需上传音频与调用厂商 API
     */
    BUILT_IN(0, "模型内置音色"),
    /**
     * 声音复刻：上传示例音频，调用厂商音色注册 API 获取 voiceId
     */
    CLONING(1, "声音复刻"),
    /**
     * 声音设计：通过文本描述生成音色（当前实时对话模型系列暂不支持）
     */
    DESIGN(2, "声音设计");

    /**
     * 类型值
     */
    private final Integer type;
    /**
     * 类型名
     */
    private final String name;

    public static boolean isBuiltIn(Integer type) {
        return Fc.equalsValue(BUILT_IN.type, type);
    }

    public static boolean isCloning(Integer type) {
        return Fc.equalsValue(CLONING.type, type);
    }

    public static boolean isDesign(Integer type) {
        return Fc.equalsValue(DESIGN.type, type);
    }

}
