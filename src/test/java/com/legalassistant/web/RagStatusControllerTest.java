package com.legalassistant.web;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import com.legalassistant.rag.LegalRagProperties;
import com.legalassistant.rag.RagBootstrapState;

@WebMvcTest(RagStatusController.class)
@EnableConfigurationProperties(LegalRagProperties.class)
class RagStatusControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private RagBootstrapState ragBootstrapState;

    @Test
    void statusReturnsResourceAndCount() throws Exception {
        when(ragBootstrapState.getFragmentCount()).thenReturn(5);

        mockMvc.perform(get("/api/rag/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.knowledgeResource").value("classpath:rag/sample-laws.json"))
                .andExpect(jsonPath("$.fragmentCount").value(5))
                .andExpect(jsonPath("$.bootstrapEnabled").value(true));
    }
}
