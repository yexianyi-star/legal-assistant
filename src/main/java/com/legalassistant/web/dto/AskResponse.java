package com.legalassistant.web.dto;

import java.util.List;

public record AskResponse(
        String answer,
        List<CitationItem> citations,
        String preliminaryAnalysis) {
}
