package com.legalassistant.llm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.legalassistant.graph.GraphQueryService;
import com.legalassistant.rag.RagRetrievalResult;
import com.legalassistant.rag.RagRetrievalService;
import com.legalassistant.web.dto.CitationItem;

import dev.langchain4j.model.chat.ChatLanguageModel;

/**
 * 编排层：RAG 引用优先合并、正文与引用条款一致性后处理（US-102 / US-103）。
 */
@ExtendWith(MockitoExtension.class)
class LegalAnswerServiceTest {

    @Mock
    private ChatLanguageModel chatLanguageModel;

    @Mock
    private RagRetrievalService ragRetrievalService;

    @Mock
    private ObjectProvider<GraphQueryService> graphQueryProvider;

    private LegalAnswerService legalAnswerService;

    @BeforeEach
    void setUp() {
        when(graphQueryProvider.getIfAvailable()).thenReturn(null);
        legalAnswerService = new LegalAnswerService(
                chatLanguageModel,
                new ObjectMapper(),
                graphQueryProvider,
                ragRetrievalService);
    }

    @Test
    void whenRagHasCitations_mergeIgnoresModelCitations() {
        var ragList = List.of(new CitationItem("law-a", "《示例法》第一条", "片段"));
        when(ragRetrievalService.retrieve("试用期？")).thenReturn(new RagRetrievalResult("ctx", ragList));
        when(chatLanguageModel.generate(anyString())).thenReturn(
                """
                        {"answer":"说明","preliminaryAnalysis":"分析","citations":[{"id":"other","title":"《别的》第二条","snippet":"x"}]}\
                        """);

        var res = legalAnswerService.answer("试用期？");

        assertThat(res.question()).isEqualTo("试用期？");
        assertThat(res.answeredAt()).isNotNull();
        assertThat(res.citations()).hasSize(1);
        assertThat(res.citations().get(0).id()).isEqualTo("law-a");
    }

    @Test
    void answer_sanitizesLawRefsNotPresentInCitationTitles() {
        var ragList = List.of(
                new CitationItem(
                        "law-labor-10",
                        "《劳动合同法》第十条（订立书面合同）",
                        "建立劳动关系应当订立书面劳动合同。"));
        when(ragRetrievalService.retrieve("q")).thenReturn(new RagRetrievalResult("ctx", ragList));
        when(chatLanguageModel.generate(anyString())).thenReturn(
                """
                        {"answer":"未签合同的责任见《劳动合同法》第八十二条。","preliminaryAnalysis":"同上。","citations":[]}\
                        """);

        var res = legalAnswerService.answer("q");

        assertThat(res.question()).isEqualTo("q");
        assertThat(res.answeredAt()).isNotNull();
        assertThat(res.answer()).doesNotContain("第八十二条");
        assertThat(res.answer()).contains("相关条款");
    }
}
