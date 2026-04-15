package com.legalassistant.rag;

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

    public String getKnowledgeResource() {
        return knowledgeResource;
    }

    public void setKnowledgeResource(String knowledgeResource) {
        this.knowledgeResource = knowledgeResource;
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
}
