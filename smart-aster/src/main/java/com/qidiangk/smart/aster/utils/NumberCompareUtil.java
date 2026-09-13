package com.qidiangk.smart.aster.utils;

import lombok.experimental.UtilityClass;
import top.jpower.core.util.utils.Fc;

import java.math.BigDecimal;

/**
 * 数值比较与宽松类型转换工具
 * <br/>
 * 面向“配置值/模型入参多为字符串、需按数值语义比较”的场景（如技能条件引擎的变量比较、区间判定）：
 * 相等比较优先数值语义（{@code 1} 与 {@code 1.0} 等价），任一侧非数值时退化为字符串比较；
 * 大小比较在任一侧非数值时返回 {@link Integer#MIN_VALUE} 作为“不可比较”哨兵，由调用方据此判定不成立。
 * <p>
 * 设计说明：本类为独立 {@link UtilityClass}，内部委托 {@link Fc} 完成空值/字符串处理，
 * 不继承 {@code Fc} 或 Hutool 数值工具——静态工具继承无多态复用收益，且会污染本类命名空间。
 *
 * @author mr.g
 */
@UtilityClass
public class NumberCompareUtil {

    /**
     * 宽松数值转换：可解析为 {@link BigDecimal} 时返回其值，否则返回 {@code null}。
     * <br/>
     * 以 {@link Fc#toStr(Object)} 字符串化并 {@code trim} 后按 {@code new BigDecimal(...)} 解析，
     * 兼容 {@code Number} 与数值字符串；{@code null}、空白、非数值字符串或解析异常统一返回 {@code null}，
     * 全程不抛异常，便于调用方以“非 null 即数值”判定。
     *
     * @param value 待转换值（可为 {@code null}）
     * @return 解析成功返回 {@link BigDecimal}；否则返回 {@code null}
     */
    public BigDecimal toDecimal(Object value) {
        if (Fc.isNull(value)) {
            return null;
        }
        try {
            return new BigDecimal(Fc.toStr(value).trim());
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 宽松相等比较：优先数值语义，退化字符串比较。
     * <ul>
     *   <li>{@code actual} 为 {@code null}：以 {@code expected} 字符串化后是否空白判定（空白视为相等）</li>
     *   <li>两侧均可解析为数值：按 {@link BigDecimal#compareTo} 判等（{@code 1} 与 {@code 1.0} 等价）</li>
     *   <li>任一侧非数值：退化为两侧字符串化后的 {@link Fc#equalsValue} 比较</li>
     * </ul>
     *
     * @param actual   实际值（通常来自会话变量，可为 {@code null}）
     * @param expected 期望值（通常来自配置的字符串，可为 {@code null}）
     * @return 相等返回 {@code true}
     */
    public boolean equalsValue(Object actual, Object expected) {
        if (Fc.isNull(actual)) {
            return Fc.isBlank(Fc.toStr(expected));
        }
        BigDecimal a = toDecimal(actual);
        BigDecimal b = toDecimal(expected);
        if (Fc.notNull(a) && Fc.notNull(b)) {
            return a.compareTo(b) == 0;
        }
        return Fc.equalsValue(Fc.toStr(actual), Fc.toStr(expected));
    }

    /**
     * 数值大小比较：返回 {@code actual} 相对 {@code expected} 的比较结果。
     * <br/>
     * 两侧均可解析为数值时返回 {@link BigDecimal#compareTo}（负/零/正）；
     * 任一侧非数值（含 {@code null}）返回 {@link Integer#MIN_VALUE} 作为“不可比较”哨兵——
     * 调用方在做 {@code > >= < <=} 判定时须显式排除该值，避免误判为成立。
     *
     * @param actual   实际值（可为 {@code null}）
     * @param expected 期望值（可为 {@code null}）
     * @return 比较结果；不可比较时为 {@link Integer#MIN_VALUE}
     */
    public int compare(Object actual, Object expected) {
        BigDecimal a = toDecimal(actual);
        BigDecimal b = toDecimal(expected);
        if (Fc.isNull(a) || Fc.isNull(b)) {
            return Integer.MIN_VALUE;
        }
        return a.compareTo(b);
    }

    /**
     * 闭区间判定：{@code value} 落在 {@code [min, max]} 内返回 {@code true}。
     * <br/>
     * {@code min} 为 {@code null} 视为下界不限，{@code max} 为 {@code null} 视为上界不限；两者皆空恒成立。
     *
     * @param value 待判定值
     * @param min   下界（含），{@code null} 表示不限
     * @param max   上界（含），{@code null} 表示不限
     * @return 落在区间内返回 {@code true}
     */
    public boolean inRange(long value, Integer min, Integer max) {
        if (Fc.notNull(min) && value < min) {
            return false;
        }
        return Fc.isNull(max) || value <= max;
    }
}
