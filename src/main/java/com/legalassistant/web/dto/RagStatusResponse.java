package com.legalassistant.web.dto;

/** GET /api/rag/status 响应：演示库配置与已入库片段数。 */
public record RagStatusResponse(String knowledgeResource, int fragmentCount, boolean bootstrapEnabled) {}
