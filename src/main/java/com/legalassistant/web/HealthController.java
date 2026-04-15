package com.legalassistant.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.legalassistant.config.LegalApiProperties;
import com.legalassistant.graph.Neo4jProperties;
import com.legalassistant.web.dto.HealthResponse;

@RestController
@RequestMapping("/api")
public class HealthController {

    private final Neo4jProperties neo4jProperties;
    private final LegalApiProperties legalApiProperties;

    public HealthController(Neo4jProperties neo4jProperties, LegalApiProperties legalApiProperties) {
        this.neo4jProperties = neo4jProperties;
        this.legalApiProperties = legalApiProperties;
    }

    @GetMapping("/health")
    public HealthResponse health() {
        return new HealthResponse(
                "UP",
                "legal-assistant",
                neo4jProperties.isEnabled(),
                legalApiProperties.getMaxQuestionLength());
    }
}
