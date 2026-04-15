package com.legalassistant.llm.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.legalassistant.web.dto.CitationItem;

@JsonIgnoreProperties(ignoreUnknown = true)
public record LlmStructuredPayload(
        String answer,
        String preliminaryAnalysis,
        List<CitationItem> citations) {
}
