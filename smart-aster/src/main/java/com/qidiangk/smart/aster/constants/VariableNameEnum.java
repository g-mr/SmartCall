package com.qidiangk.smart.aster.constants;

import lombok.Getter;

import java.util.Arrays;
import java.util.List;

/**
 * @author mr.g
 */

@Getter
public enum VariableNameEnum {

    /**
     * 录音文件ID
     */
    RECORD_ID("recordId"),
    /**
     * 转人工文件录音
     */
    TRANSFER_RECORD_ID("transferRecordId"),
    /**
     * 路由ID
     */
    ROUTE_ID("routeId"),
    /**
     * 智能体ID
     */
    AGENT_ID("agentId"),
    /**
     * 线路ID
     */
    LINE_ID("lineId"),
    /**
     * 外呼参数
     */
    PARAMS("params");

    private final String name;

    VariableNameEnum(String name) {
        this.name = name;
    }

    public static List<String> toArray() {
        return Arrays.stream(VariableNameEnum.values()).map(VariableNameEnum::toValue).toList();
    }

    public String toValue() {
        return name;
    }

    @Override
    public String toString() {
        return name;
    }
}
