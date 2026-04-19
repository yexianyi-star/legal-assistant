package com.legalassistant.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import com.legalassistant.config.LegalApiProperties;
import com.legalassistant.graph.Neo4jProperties;
import com.legalassistant.rag.LegalRagProperties;

@WebMvcTest(HealthController.class)
@EnableConfigurationProperties({Neo4jProperties.class, LegalApiProperties.class, LegalRagProperties.class})
@TestPropertySource(properties = "legal.neo4j.enabled=true")
class HealthControllerNeo4jEnabledTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void healthReturnsNeo4jEnabledWhenConfigured() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.service").value("legal-assistant"))
                .andExpect(jsonPath("$.neo4jEnabled").value(true))
                .andExpect(jsonPath("$.maxQuestionLength").value(4000))
                .andExpect(jsonPath("$.ragTopK").value(4))
                .andExpect(jsonPath("$.ragMinScore").value(0.32));
    }
}
