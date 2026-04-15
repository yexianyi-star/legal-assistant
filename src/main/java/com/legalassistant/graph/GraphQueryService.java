package com.legalassistant.graph;

import java.util.List;
import java.util.stream.Collectors;

import org.neo4j.driver.Driver;
import org.neo4j.driver.Record;
import org.neo4j.driver.Result;
import org.neo4j.driver.Session;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/**
 * 根据法条 id 查询与案件、示例判决的关联，供生成阶段融合（US-401 最小实现）。
 */
@Service
@ConditionalOnProperty(prefix = "legal.neo4j", name = "enabled", havingValue = "true")
public class GraphQueryService {

    private static final Logger log = LoggerFactory.getLogger(GraphQueryService.class);

    private final Driver driver;

    public GraphQueryService(Driver driver) {
        this.driver = driver;
    }

    /**
     * @param statuteIds 与向量库片段 metadata.id 对齐（如 law-labor-82）
     */
    public String summarizeSubgraph(List<String> statuteIds) {
        if (statuteIds == null || statuteIds.isEmpty()) {
            return "";
        }
        List<String> ids = statuteIds.stream().filter(s -> s != null && !s.isBlank()).distinct().toList();
        if (ids.isEmpty()) {
            return "";
        }
        try (Session session = driver.session()) {
            Result result = session.run(
                    """
                            UNWIND $ids AS sid
                            MATCH (s:Statute {id: sid})
                            OPTIONAL MATCH (j:Judgment)-[:CITES]->(s)
                            OPTIONAL MATCH (c:Case)-[:INVOLVES]->(s)
                            RETURN s.id AS sid,
                                   s.title AS stitle,
                                   collect(DISTINCT j.title) AS judgments,
                                   collect(DISTINCT c.title) AS cases
                            """,
                    org.neo4j.driver.Values.parameters("ids", ids));
            StringBuilder sb = new StringBuilder();
            while (result.hasNext()) {
                Record rec = result.next();
                sb.append("- 法条 ")
                        .append(rec.get("sid").asString())
                        .append(" ")
                        .append(rec.get("stitle").asString())
                        .append("\n");
                var jList = rec.get("judgments").asList(v -> v.asString());
                if (!jList.isEmpty()) {
                    sb.append("  关联示例判决：")
                            .append(jList.stream().filter(x -> !x.isBlank()).collect(Collectors.joining("；")))
                            .append("\n");
                }
                var cList = rec.get("cases").asList(v -> v.asString());
                if (!cList.isEmpty()) {
                    sb.append("  关联示例案件：")
                            .append(cList.stream().filter(x -> !x.isBlank()).collect(Collectors.joining("；")))
                            .append("\n");
                }
            }
            return sb.toString().trim();
        } catch (Exception e) {
            log.warn("Neo4j 子图查询失败，已降级忽略：{}", e.getMessage());
            return "";
        }
    }
}
