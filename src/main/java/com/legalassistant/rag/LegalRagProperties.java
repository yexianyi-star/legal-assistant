package com.legalassistant.rag;

import java.util.ArrayList;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

@ConfigurationProperties(prefix = "legal.rag")
@Validated
public class LegalRagProperties {

    /** 法规片段 JSON 资源（classpath: 或 file:），与 US-201 可配置入口对齐 */
    @NotBlank
    private String knowledgeResource = "classpath:rag/sample-laws.json";
    /** 可选：附加法规片段资源列表（用于分文件维护） */
    private List<String> additionalKnowledgeResources = new ArrayList<>();

    /** 向量相似度检索条数（Top-K），对齐 US-301 / US-302 */
    @Min(1)
    @Max(100)
    private int topK = 4;

    /** 最低相似度阈值，过低会放宽命中、过高可能无结果 */
    @DecimalMin(value = "0.0", inclusive = true)
    @DecimalMax(value = "1.0", inclusive = true)
    private double minScore = 0.32;

    /** 是否在启动时嵌入并灌入法规片段；false 时跳过（向量库为空，RAG 无命中） */
    private boolean bootstrapEnabled = true;

    /**
     * 可选：向量索引持久化路径（相对/绝对路径均可，扩展名建议 .json）。
     * 留空则仅使用进程内内存，重启后需重新灌库。
     * 灌库成功后会写入该文件；若 {@code bootstrap-enabled=false} 且该文件存在，则启动时从文件加载索引（无需再调 Ollama 嵌入）。
     */
    private String embeddingStoreFile = "";

    public String getKnowledgeResource() {
        return knowledgeResource;
    }

    public void setKnowledgeResource(String knowledgeResource) {
        this.knowledgeResource = knowledgeResource;
    }

    public List<String> getAdditionalKnowledgeResources() {
        return additionalKnowledgeResources;
    }

    public void setAdditionalKnowledgeResources(List<String> additionalKnowledgeResources) {
        this.additionalKnowledgeResources = additionalKnowledgeResources != null
                ? additionalKnowledgeResources
                : new ArrayList<>();
    }

    public int getTopK() {
        return topK;
    }

    public void setTopK(int topK) {
        this.topK = topK;
    }

    public double getMinScore() {
        return minScore;
    }

    public void setMinScore(double minScore) {
        this.minScore = minScore;
    }

    public boolean isBootstrapEnabled() {
        return bootstrapEnabled;
    }

    public void setBootstrapEnabled(boolean bootstrapEnabled) {
        this.bootstrapEnabled = bootstrapEnabled;
    }

    public String getEmbeddingStoreFile() {
        return embeddingStoreFile;
    }

    public void setEmbeddingStoreFile(String embeddingStoreFile) {
        this.embeddingStoreFile = embeddingStoreFile != null ? embeddingStoreFile : "";
    }
}
