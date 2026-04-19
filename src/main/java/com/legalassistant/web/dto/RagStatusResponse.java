package com.legalassistant.web.dto;

import java.util.List;

/** GET /api/rag/status 响应：演示库配置与已入库片段数。 */
public record RagStatusResponse(
        String knowledgeResource,
        int fragmentCount,
        boolean bootstrapEnabled,
        int resourceCount,
        List<String> additionalKnowledgeResources,
        String embeddingStoreFile,
        String bootstrapError) {}
