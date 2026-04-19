package com.legalassistant.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.legalassistant.config.LegalApiProperties;
import com.legalassistant.graph.Neo4jProperties;
import com.legalassistant.rag.LegalRagProperties;
import com.legalassistant.web.dto.HealthResponse;

@RestController
@RequestMapping("/api")
public class HealthController {

    private final Neo4jProperties neo4jProperties;
    private final LegalApiProperties legalApiProperties;
    private final LegalRagProperties legalRagProperties;

    public HealthController(
            Neo4jProperties neo4jProperties,
            LegalApiProperties legalApiProperties,
            LegalRagProperties legalRagProperties) {
        this.neo4jProperties = neo4jProperties;
        this.legalApiProperties = legalApiProperties;
        this.legalRagProperties = legalRagProperties;
    }

    @GetMapping("/health")
    public HealthResponse health() {
        return new HealthResponse(
                "UP",
                "legal-assistant",
                neo4jProperties.isEnabled(),
                legalApiProperties.getMaxQuestionLength(),
                legalRagProperties.getTopK(),
                legalRagProperties.getMinScore());
    }
}
