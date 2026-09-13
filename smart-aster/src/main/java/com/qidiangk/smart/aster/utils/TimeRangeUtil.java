package com.qidiangk.smart.aster.utils;

import lombok.experimental.UtilityClass;
import lombok.extern.slf4j.Slf4j;
import top.jpower.core.util.utils.DateUtil;
import top.jpower.core.util.utils.Fc;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * 时间段（当日时刻区间）解析与判定工具
 * <br/>
 * 收敛“当前时刻是否落在某个 HH:mm[:ss] 时间段内”的通用判定，支持跨零点区间（如 22:00~06:00）。
 * 独立 {@link UtilityClass}，解析与判定均不抛异常（非法输入降级为 {@code null}/{@code false}）。
 *
 * @author mr.g
 */
@Slf4j
@UtilityClass
public class TimeRangeUtil extends DateUtil {

    /** 时间解析格式：兼容 HH:mm 与 HH:mm:ss */
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm[:ss]");

    /**
     * 解析时间字符串为 {@link LocalTime}，兼容 {@code HH:mm} 与 {@code HH:mm:ss}。
     * <br/>
     * 入参空白或格式非法时记告警并返回 {@code null}，不抛异常。
     *
     * @param text 时间字符串（如 {@code 09:30} / {@code 09:30:00}，可为 {@code null}）
     * @return 解析成功返回 {@link LocalTime}；否则返回 {@code null}
     */
    public LocalTime parseTime(String text) {
        if (Fc.isBlank(text)) {
            return null;
        }
        try {
            return LocalTime.parse(text.trim(), TIME_FORMAT);
        } catch (Exception e) {
            log.warn("[TimeRange] 时间格式非法(期望 HH:mm[:ss]), value={}==>>{}", text, e.getMessage());
            return null;
        }
    }

    /**
     * 闭区间时间段判定：{@code start <= now <= end} 时返回 {@code true}。
     * <br/>
     * 当 {@code start} 晚于 {@code end} 时视为跨零点区间（如 22:00~06:00），
     * 判定条件为 {@code now >= start} 或 {@code now <= end}；
     * {@code now}/{@code start}/{@code end} 任一为 {@code null} 时返回 {@code false}。
     *
     * @param now   待判定的当前时刻
     * @param start 区间起点（含）
     * @param end   区间终点（含）
     * @return 落在区间内返回 {@code true}；任一入参为 {@code null} 返回 {@code false}
     */
    public boolean isInTimeRange(LocalTime now, LocalTime start, LocalTime end) {
        if (Fc.isNull(now) || Fc.isNull(start) || Fc.isNull(end)) {
            return false;
        }
        return start.isAfter(end)
                // 跨零点区间（如 22:00 ~ 06:00）：now >= start 或 now <= end
                ? !now.isBefore(start) || !now.isAfter(end)
                // 常规闭区间：start <= now <= end
                : !now.isBefore(start) && !now.isAfter(end);
    }
}
