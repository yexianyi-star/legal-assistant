package com.legalassistant.rag;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.output.Response;
import dev.langchain4j.store.embedding.EmbeddingMatch;
import dev.langchain4j.store.embedding.EmbeddingSearchRequest;
import dev.langchain4j.store.embedding.EmbeddingSearchResult;
import dev.langchain4j.store.embedding.EmbeddingStore;

/**
 * RAG：命中时拼装上下文与引用；异常时降级为空（US-301 / US-302）。
 */
@ExtendWith(MockitoExtension.class)
class RagRetrievalServiceTest {

    @Mock
    private EmbeddingModel embeddingModel;

    @Mock
    private EmbeddingStore<TextSegment> embeddingStore;

    private LegalRagProperties ragProperties;

    @BeforeEach
    void setUp() {
        ragProperties = new LegalRagProperties();
    }

    @Test
    void retrieve_whenEmbedFails_returnsEmptyContextAndNoCitations() {
        when(embeddingModel.embed(anyString())).thenThrow(new RuntimeException("embedding unavailable"));
        RagRetrievalService svc = new RagRetrievalService(embeddingModel, embeddingStore, ragProperties);

        RagRetrievalResult r = svc.retrieve("劳动合同二倍工资如何主张？");

        assertThat(r.contextBlock()).isEmpty();
        assertThat(r.citations()).isEmpty();
    }

    @Test
    @SuppressWarnings("unchecked")
    void retrieve_whenSearchHits_buildsContextBlockAndCitations() {
        Embedding emb = Embedding.from(new float[] {0.1f, 0.2f});
        when(embeddingModel.embed(anyString())).thenReturn(Response.from(emb));

        TextSegment seg = TextSegment.from(
                "建立劳动关系，应当订立书面劳动合同。",
                Metadata.from("id", "law-labor-10").put("title", "《劳动合同法》第十条（订立书面合同）"));
        EmbeddingMatch<TextSegment> match = mock(EmbeddingMatch.class);
        when(match.embedded()).thenReturn(seg);

        EmbeddingSearchResult<TextSegment> searchResult = mock(EmbeddingSearchResult.class);
        when(searchResult.matches()).thenReturn(List.of(match));
        when(embeddingStore.search(any(EmbeddingSearchRequest.class))).thenReturn(searchResult);

        RagRetrievalService svc = new RagRetrievalService(embeddingModel, embeddingStore, ragProperties);
        RagRetrievalResult r = svc.retrieve("用人单位一直不签书面合同怎么办？");

        assertThat(r.citations()).hasSize(1);
        assertThat(r.citations().get(0).id()).isEqualTo("law-labor-10");
        assertThat(r.citations().get(0).title()).contains("第十条");
        assertThat(r.contextBlock()).contains("law-labor-10");
        assertThat(r.contextBlock()).contains("建立劳动关系");
    }
}
