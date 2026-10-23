package com.qidiangk.smart.aster.realtime.knowledge.retriever;

import lombok.Data;
import lombok.experimental.Accessors;
import top.jpower.core.util.utils.Fc;

import java.util.ArrayList;
import java.util.List;

/**
 * 检索结果（厂商中立）
 *
 * @author mr.g
 */
@Data
@Accessors(chain = true)
public class KbResult {

    /** 命中片段（无命中为空列表，不为 null） */
    private List<KbChunk> chunks = new ArrayList<>();
    /** 命中最高分（用于阈值闸门） */
    private Double bestScore;

    /** 是否命中：有片段且（来源无分数或最高分达阈值） */
    public boolean hit(double threshold) {
        return Fc.isNotEmpty(chunks) && (bestScore == null || bestScore >= threshold);
    }

    /** 按阈值过滤片段（score 为空的片段视为来源未提供分数，保留） */
    public static List<KbChunk> filterByScore(List<KbChunk> chunks, Double threshold) {
        if (Fc.isEmpty(chunks)) {
            return List.of();
        }
        if (threshold == null) {
            return new ArrayList<>(chunks);
        }
        return chunks.stream()
                .filter(c -> c.getScore() == null || c.getScore() >= threshold)
                .toList();
    }
}
