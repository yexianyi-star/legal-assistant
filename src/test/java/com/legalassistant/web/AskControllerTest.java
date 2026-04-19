package com.legalassistant.web;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.legalassistant.config.LegalApiProperties;
import com.legalassistant.llm.LegalAnswerService;
import com.legalassistant.web.dto.AskResponse;
import com.legalassistant.web.dto.CitationItem;

@WebMvcTest(AskController.class)
@Import(ApiExceptionHandler.class)
@EnableConfigurationProperties(LegalApiProperties.class)
class AskControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private LegalAnswerService legalAnswerService;

    @Test
    void askReturnsStructuredBody() throws Exception {
        when(legalAnswerService.answer(eq("试用期最长多久？")))
                .thenReturn(new AskResponse(
                        "试用期最长多久？",
                        "说明",
                        List.of(new CitationItem("law-labor-19", "《劳动合同法》第十九条", "片段")),
                        "初步分析",
                        "- 法条 law-labor-19 《劳动合同法》第十九条",
                        Instant.parse("2026-01-15T08:00:00Z")));

        mockMvc.perform(post("/api/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"试用期最长多久？\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.question").value("试用期最长多久？"))
                .andExpect(jsonPath("$.answer").value("说明"))
                .andExpect(jsonPath("$.preliminaryAnalysis").value("初步分析"))
                .andExpect(jsonPath("$.graphSummary").value("- 法条 law-labor-19 《劳动合同法》第十九条"))
                .andExpect(jsonPath("$.citations[0].id").value("law-labor-19"))
                .andExpect(jsonPath("$.answeredAt").value("2026-01-15T08:00:00Z"));
    }

    @Test
    void askRejectsBlankQuestion() throws Exception {
        mockMvc.perform(post("/api/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("问题内容不能为空"));
    }

    @Test
    void askRejectsTooLongQuestion() throws Exception {
        String longQuestion = "问".repeat(4001);
        mockMvc.perform(post("/api/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"" + longQuestion + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("问题内容过长（最多 4000 字）"));
    }
}
