package com.legalassistant.web.dto;

import java.time.Instant;
import java.util.List;

public record AskResponse(
        /** 后端实际受理的问题文本（与请求体一致，便于前端与日志对齐） */
        String question,
        String answer,
        List<CitationItem> citations,
        String preliminaryAnalysis,
        String graphSummary,
        /** 后端完成应答编排的时间（UTC，JSON 为 ISO-8601） */
        Instant answeredAt) {
}
