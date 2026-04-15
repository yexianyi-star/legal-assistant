package com.legalassistant.rag;

import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.legalassistant.web.dto.CitationItem;

import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.output.Response;
import dev.langchain4j.store.embedding.EmbeddingMatch;
import dev.langchain4j.store.embedding.EmbeddingSearchRequest;
import dev.langchain4j.store.embedding.EmbeddingSearchResult;
import dev.langchain4j.store.embedding.EmbeddingStore;

/**
 * 法规向量检索（LangChain4j：EmbeddingModel + EmbeddingStore + EmbeddingSearchRequest），
 * 对齐 US-302「将检索片段组织为 RAG 上下文」的可替换组件。
 */
@Service
public class RagRetrievalService {

    private static final Logger log = LoggerFactory.getLogger(RagRetrievalService.class);

    private final EmbeddingModel embeddingModel;
    private final EmbeddingStore<TextSegment> embeddingStore;
    private final LegalRagProperties ragProperties;

    public RagRetrievalService(
            EmbeddingModel embeddingModel,
            EmbeddingStore<TextSegment> embeddingStore,
            LegalRagProperties ragProperties) {
        this.embeddingModel = embeddingModel;
        this.embeddingStore = embeddingStore;
        this.ragProperties = ragProperties;
    }

    public RagRetrievalResult retrieve(String question) {
        try {
            Response<Embedding> embRes = embeddingModel.embed(question);
            Embedding queryEmbedding = embRes.content();
            int k = Math.max(1, ragProperties.getTopK());
            double min = ragProperties.getMinScore();
            EmbeddingSearchRequest req = EmbeddingSearchRequest.builder()
                    .queryEmbedding(queryEmbedding)
                    .maxResults(k)
                    .minScore(min)
                    .build();
            EmbeddingSearchResult<TextSegment> result = embeddingStore.search(req);
            List<CitationItem> citations = new ArrayList<>();
            StringBuilder block = new StringBuilder();
            int i = 1;
            for (EmbeddingMatch<TextSegment> m : result.matches()) {
                TextSegment seg = m.embedded();
                Metadata meta = seg.metadata();
                String id = meta.get("id");
                String title = meta.get("title");
                String snippet = snippet(seg.text());
                if (id == null) {
                    id = "seg-" + i;
                }
                if (title == null) {
                    title = "(无标题)";
                }
                citations.add(new CitationItem(id, title, snippet));
                block.append("[").append(id).append("] ").append(title).append("\n");
                block.append(seg.text()).append("\n\n");
                i++;
            }
            return new RagRetrievalResult(block.toString().trim(), citations);
        } catch (Exception e) {
            log.warn("RAG 检索失败，将仅使用大模型：{}", e.getMessage());
            return new RagRetrievalResult("", List.of());
        }
    }

    private static String snippet(String text) {
        if (text == null) {
            return "";
        }
        String t = text.trim();
        if (t.length() <= 320) {
            return t;
        }
        return t.substring(0, 320) + "…";
    }
}
