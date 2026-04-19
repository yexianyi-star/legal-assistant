package com.legalassistant.web.dto;

/** GET /api/health 响应。 */
public record HealthResponse(
        String status,
        String service,
        boolean neo4jEnabled,
        int maxQuestionLength,
        int ragTopK,
        double ragMinScore) {}
