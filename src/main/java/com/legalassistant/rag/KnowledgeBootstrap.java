package com.legalassistant.rag;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore;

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
            applyStateWhenBootstrapSkipped();
            return;
        }
        List<TextSegment> segments;
        try {
            segments = loadSegmentsFromResources();
        } catch (IOException e) {
            String msg = "无法读取法规片段资源: " + e.getMessage();
            log.error("无法读取法规片段资源 {}: {}", ragProperties.getKnowledgeResource(), e.getMessage());
            ragBootstrapState.markError(msg);
            return;
        }
        if (segments.isEmpty()) {
            log.warn("法规片段列表为空，跳过入库（请检查 {}）", ragProperties.getKnowledgeResource());
            ragBootstrapState.markError("法规片段列表为空");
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
                ragBootstrapState.markError("片段嵌入失败: " + e.getMessage());
                return;
            }
        }
        ragBootstrapState.markIngested(n);
        log.info("RAG 法规库已入库 {} 条片段（来源：{}）", n, ragProperties.getKnowledgeResource());
        persistEmbeddingStoreIfConfigured(n);
    }

    private void applyStateWhenBootstrapSkipped() {
        String ef = ragProperties.getEmbeddingStoreFile();
        if (ef == null || ef.isBlank()) {
            log.info("RAG 法规灌入已关闭（legal.rag.bootstrap-enabled=false），向量库为空");
            ragBootstrapState.markIngested(0);
            return;
        }
        Path storePath = Paths.get(ef.trim());
        Path fc = RagEmbeddingPersistencePaths.fragmentCountPath(storePath);
        if (Files.isRegularFile(storePath) && Files.isRegularFile(fc)) {
            try {
                int c = Integer.parseInt(Files.readString(fc, StandardCharsets.UTF_8).trim());
                ragBootstrapState.markIngested(c);
                log.info("RAG 未重新灌库，使用已持久化的向量索引（{} 条，{}）", c, storePath.toAbsolutePath());
            } catch (Exception e) {
                ragBootstrapState.markError("读取持久化片段计数失败: " + e.getMessage());
            }
        } else {
            log.warn("RAG 灌库已关闭且未找到持久化索引或 .fragcount 文件，向量检索将为空（请检查 {}）", storePath.toAbsolutePath());
            ragBootstrapState.markIngested(0);
        }
    }

    private void persistEmbeddingStoreIfConfigured(int fragmentCount) {
        String ef = ragProperties.getEmbeddingStoreFile();
        if (ef == null || ef.isBlank()) {
            return;
        }
        if (!(embeddingStore instanceof InMemoryEmbeddingStore)) {
            return;
        }
        try {
            Path path = Paths.get(ef.trim());
            Path parent = path.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            @SuppressWarnings("unchecked")
            InMemoryEmbeddingStore<TextSegment> store = (InMemoryEmbeddingStore<TextSegment>) embeddingStore;
            store.serializeToFile(path);
            Files.writeString(
                    RagEmbeddingPersistencePaths.fragmentCountPath(path),
                    Integer.toString(fragmentCount),
                    StandardCharsets.UTF_8);
            log.info("RAG 向量索引已持久化至 {}", path.toAbsolutePath());
        } catch (Exception e) {
            log.warn("RAG 向量索引持久化失败（检索仍可用，重启后可能丢失）：{}", e.getMessage());
        }
    }

    private List<TextSegment> loadSegmentsFromResources() throws IOException {
        List<String> resourcePaths = new ArrayList<>();
        resourcePaths.add(ragProperties.getKnowledgeResource());
        resourcePaths.addAll(ragProperties.getAdditionalKnowledgeResources());

        List<TextSegment> out = new ArrayList<>();
        Set<String> seenIds = new LinkedHashSet<>();
        for (String path : resourcePaths) {
            if (path == null || path.isBlank()) {
                continue;
            }
            out.addAll(loadSegmentsFromResource(path.trim(), seenIds));
        }
        return out;
    }

    private List<TextSegment> loadSegmentsFromResource(String path, Set<String> seenIds) throws IOException {
        Resource resource = resourceLoader.getResource(path);
        if (!resource.exists() || !resource.isReadable()) {
            throw new IOException("资源不可读或不存在: " + path);
        }
        List<LawSnippetParser.Row> rows;
        try (InputStream in = resource.getInputStream()) {
            rows = objectMapper.readValue(in, new TypeReference<List<LawSnippetParser.Row>>() {});
        }
        return LawSnippetParser.toSegments(rows, seenIds, path);
    }
}
