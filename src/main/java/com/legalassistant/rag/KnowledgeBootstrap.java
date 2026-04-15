package com.legalassistant.rag;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingStore;

/**
 * 启动时从可配置资源读取结构化法条片段并灌入向量库（对齐 US-201 可重复、可配置入口）。
 */
@Component
public class KnowledgeBootstrap {

    private static final Logger log = LoggerFactory.getLogger(KnowledgeBootstrap.class);

    private final EmbeddingModel embeddingModel;
    private final EmbeddingStore<TextSegment> embeddingStore;
    private final LegalRagProperties ragProperties;
    private final RagBootstrapState ragBootstrapState;
    private final ResourceLoader resourceLoader;
    private final ObjectMapper objectMapper;

    public KnowledgeBootstrap(
            EmbeddingModel embeddingModel,
            EmbeddingStore<TextSegment> embeddingStore,
            LegalRagProperties ragProperties,
            RagBootstrapState ragBootstrapState,
            ResourceLoader resourceLoader,
            ObjectMapper objectMapper) {
        this.embeddingModel = embeddingModel;
        this.embeddingStore = embeddingStore;
        this.ragProperties = ragProperties;
        this.ragBootstrapState = ragBootstrapState;
        this.resourceLoader = resourceLoader;
        this.objectMapper = objectMapper;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void ingestSamples() {
        if (!ragProperties.isBootstrapEnabled()) {
            log.info("RAG 法规灌入已关闭（legal.rag.bootstrap-enabled=false），向量库为空");
            ragBootstrapState.markIngested(0);
            return;
        }
        List<TextSegment> segments;
        try {
            segments = loadSegmentsFromResource();
        } catch (IOException e) {
            log.error("无法读取法规片段资源 {}: {}", ragProperties.getKnowledgeResource(), e.getMessage());
            return;
        }
        if (segments.isEmpty()) {
            log.warn("法规片段列表为空，跳过入库（请检查 {}）", ragProperties.getKnowledgeResource());
            return;
        }
        int n = 0;
        for (TextSegment seg : segments) {
            try {
                var emb = embeddingModel.embed(seg.text()).content();
                embeddingStore.add(emb, seg);
                n++;
            } catch (Exception e) {
                log.warn("片段嵌入失败（可检查 Ollama 是否已拉取 nomic-embed-text）: {}", e.getMessage());
                return;
            }
        }
        ragBootstrapState.markIngested(n);
        log.info("RAG 法规库已入库 {} 条片段（来源：{}）", n, ragProperties.getKnowledgeResource());
    }

    private List<TextSegment> loadSegmentsFromResource() throws IOException {
        Resource resource = resourceLoader.getResource(ragProperties.getKnowledgeResource());
        if (!resource.exists() || !resource.isReadable()) {
            throw new IOException("资源不可读或不存在");
        }
        List<LawSnippetRecord> rows;
        try (InputStream in = resource.getInputStream()) {
            rows = objectMapper.readValue(in, new TypeReference<List<LawSnippetRecord>>() {});
        }
        List<TextSegment> out = new ArrayList<>();
        if (rows == null) {
            return out;
        }
        for (LawSnippetRecord row : rows) {
            if (row == null || row.id() == null || row.id().isBlank()
                    || row.title() == null || row.title().isBlank()
                    || row.text() == null || row.text().isBlank()) {
                log.warn("跳过无效法规片段记录（需非空 id、title、text）");
                continue;
            }
            Metadata meta = Metadata.from("id", row.id().trim()).put("title", row.title().trim());
            out.add(TextSegment.from(row.text().trim(), meta));
        }
        return out;
    }

    private record LawSnippetRecord(String id, String title, String text) {}
}
