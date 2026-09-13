package com.qidiangk.smart.aster.utils;

import lombok.experimental.UtilityClass;
import lombok.extern.slf4j.Slf4j;
import top.jpower.core.util.constants.StringPool;
import top.jpower.core.util.utils.Fc;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * 面向文本匹配的字符串处理工具（正则查找 + 匹配前规范化）
 * <br/>
 * 收敛技能条件引擎等场景中重复的文本处理逻辑：
 * <ul>
 *   <li>{@link #matchRegex}：带编译缓存的安全正则查找，非法正则降级为“未命中”并告警，不抛异常</li>
 *   <li>{@link #normalize}：匹配前去除标点/符号/分隔符/空白，规避用户口播转写中的标点差异</li>
 * </ul>
 * 设计说明：独立 {@link UtilityClass}，正则缓存内置于本类；不继承 {@code Fc}/Hutool 字符串工具，
 * 避免静态方法继承带来的命名空间污染。
 *
 * @author mr.g
 */
@Slf4j
@UtilityClass
public class StrMatchUtil {

    /** 正则编译缓存：配置驱动的正则数量有限，缓存以避免重复编译（线程安全） */
    private static final Map<String, Pattern> PATTERN_CACHE = new ConcurrentHashMap<>();

    /** 匹配前规范化去除的字符集：标点(\p{P}) + 符号(\p{S}) + 分隔符(\p{Z}) + 空白(\s) */
    private static final Pattern PUNCTUATION = Pattern.compile("[\\p{P}\\p{S}\\p{Z}\\s]+");

    /**
     * 缓存式安全正则查找：{@code regex} 命中 {@code text} 的任意子串即返回 {@code true}。
     * <br/>
     * 正则按 {@code regex} 文本缓存编译结果（{@link #PATTERN_CACHE}）；采用 {@link java.util.regex.Matcher#find()}
     * 语义（部分匹配）。{@code regex} 为空白返回 {@code false}；正则非法时记告警并返回 {@code false}，全程不抛异常。
     *
     * @param text  目标文本（调用方通常已 {@link #normalize} 规范化）
     * @param regex 正则表达式
     * @return 命中返回 {@code true}；{@code regex} 空白或非法返回 {@code false}
     */
    public boolean matchRegex(String text, String regex) {
        if (Fc.isBlank(regex)) {
            return false;
        }
        try {
            return PATTERN_CACHE.computeIfAbsent(regex, Pattern::compile).matcher(text).find();
        } catch (Exception e) {
            log.warn("[StrMatch] 正则非法, regex={}==>>{}", regex, e.getMessage());
            return false;
        }
    }

    /**
     * 匹配前文本规范化：去除全部标点、符号、分隔符与空白字符。
     * <br/>
     * 用于关键词/正则匹配前统一口径，规避转写文本中的标点差异；不改变中英文与数字本身。
     * 入参为空白（{@code null}/空串/纯空白）时返回空串 {@link StringPool#EMPTY}。
     *
     * @param text 原始文本（可为 {@code null}）
     * @return 去标点后的规范化文本；入参空白时返回空串
     */
    public String normalize(String text) {
        if (Fc.isBlank(text)) {
            return StringPool.EMPTY;
        }
        return PUNCTUATION.matcher(text).replaceAll(StringPool.EMPTY);
    }
}
