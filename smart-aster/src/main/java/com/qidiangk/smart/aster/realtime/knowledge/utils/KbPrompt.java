package com.qidiangk.smart.aster.realtime.knowledge.utils;

import cn.hutool.core.util.StrUtil;
import com.qidiangk.smart.aster.realtime.knowledge.retriever.KbChunk;
import top.jpower.core.util.utils.Fc;

import java.util.List;

/**
 * KB-RAG 增强模板：把检索片段组织成“仅依据已知信息作答”的指令文本。
 * <br/>
 * 段落统一拼为 {@code #### {title}\n{content}}（与 MaxKB 原生工作流 data 字段同款），
 * 拼接后按 {@link KbConstants#MAX_CONTEXT_CHARS} 截断，防 token 溢出与 lost-in-the-middle。
 *
 * @author mr.g
 */
public final class KbPrompt {

    private KbPrompt() {
    }

    /** 通道 I 增强指令头 */
    private static final String AUGMENT_HEADER =
            "你是电话客服。请【仅依据】下列“已知信息”回答用户问题；信息不足以回答时，"
                    + "坦诚说明并自然引导，严禁编造。回答口语化、简短（≤2 句），适合语音播报。";

    /** 通道 I：命中片段 → instruct 指令（增强模板） */
    public static String augment(List<KbChunk> chunks, String userText) {
        return AUGMENT_HEADER + "\n\n已知信息：\n" + formatChunks(chunks) + "\n\n问题：" + StrUtil.nullToEmpty(userText);
    }

    /** 通道 T：命中片段 → 工具回传 output */
    public static String toolOutput(List<KbChunk> chunks, String query) {
        return "已检索到与「" + StrUtil.nullToEmpty(query) + "」相关的知识库内容。"
                + "请【仅依据】以下内容，用口语化、简短（≤2 句）的话术回答用户；信息不足时坦诚说明，严禁编造：\n"
                + formatChunks(chunks);
    }

    /** 通道 T：未命中 → 工具回传 output（引导模型用自身能力自然作答，fail-open） */
    public static String noHit(String query) {
        return "知识库未检索到与「" + StrUtil.nullToEmpty(query) + "」相关的内容。"
                + "请基于你自身能力，口语化、简短（≤2 句）地自然回答用户；不确定时坦诚说明并引导，严禁编造。";
    }

    /** 通道 T：模型未给出有效检索问题 → 工具回传 output */
    public static String noQuery() {
        return "检索问题为空。请补全用户要查询的具体问题后重新调用本工具；若信息不足，请先自然地向用户询问，不要编造。";
    }

    /** 段落拼接：{@code #### {title}\n{content}}，超 {@link KbConstants#MAX_CONTEXT_CHARS} 截断 */
    private static String formatChunks(List<KbChunk> chunks) {
        if (Fc.isEmpty(chunks)) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (KbChunk c : chunks) {
            if (Fc.isNull(c) || Fc.isBlank(c.getContent())) {
                continue;
            }
            String block = "#### " + StrUtil.blankToDefault(c.getTitle(), "相关知识") + "\n" + c.getContent() + "\n";
            if (sb.length() + block.length() > KbConstants.MAX_CONTEXT_CHARS) {
                break;
            }
            sb.append(block);
        }
        return sb.toString().trim();
    }
}
