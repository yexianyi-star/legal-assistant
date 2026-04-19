package com.legalassistant.rag;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.segment.TextSegment;

/**
 * 将结构化法规 JSON 行转为可入库片段；跳过非法行并按 id 去重（US-201 / US-203）。
 */
public final class LawSnippetParser {

    private static final Logger log = LoggerFactory.getLogger(LawSnippetParser.class);

    public record Row(String id, String title, String text) {}

    private LawSnippetParser() {}

    /**
     * @param rows           JSON 反序列化结果，可为 null
     * @param seenIds        跨文件去重：已成功加入的 id
     * @param resourcePath   仅用于日志（例如 classpath:rag/foo.json）
     */
    public static List<TextSegment> toSegments(List<Row> rows, Set<String> seenIds, String resourcePath) {
        List<TextSegment> out = new ArrayList<>();
        if (rows == null) {
            return out;
        }
        for (Row row : rows) {
            if (row == null || row.id() == null || row.id().isBlank()
                    || row.title() == null || row.title().isBlank()
                    || row.text() == null || row.text().isBlank()) {
                log.warn("跳过无效法规片段记录（需非空 id、title、text）");
                continue;
            }
            String id = row.id().trim();
            if (!seenIds.add(id)) {
                log.warn("跳过重复法规片段 id={}（来源：{}）", id, resourcePath);
                continue;
            }
            Metadata meta = Metadata.from("id", id).put("title", row.title().trim());
            out.add(TextSegment.from(row.text().trim(), meta));
        }
        return out;
    }
}
