package com.legalassistant.graph;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.neo4j.driver.Driver;
import org.neo4j.driver.Session;
import org.neo4j.driver.Value;

/**
 * 事理图谱查询失败时降级为空摘要，不拖垮问答主链路（US-401）。
 */
@ExtendWith(MockitoExtension.class)
class GraphQueryServiceTest {

    @Mock
    private Driver driver;

    @Mock
    private Session session;

    @Test
    void summarizeSubgraph_nullOrEmpty_doesNotUseDriver() {
        GraphQueryService svc = new GraphQueryService(driver);
        assertThat(svc.summarizeSubgraph(null)).isEmpty();
        assertThat(svc.summarizeSubgraph(List.of())).isEmpty();
        verifyNoInteractions(driver);
    }

    @Test
    void summarizeSubgraph_queryThrows_returnsEmptyString() {
        when(driver.session()).thenReturn(session);
        when(session.run(anyString(), any(Value.class))).thenThrow(new RuntimeException("bolt unavailable"));
        GraphQueryService svc = new GraphQueryService(driver);
        assertThat(svc.summarizeSubgraph(List.of("law-labor-82"))).isEmpty();
    }
}
