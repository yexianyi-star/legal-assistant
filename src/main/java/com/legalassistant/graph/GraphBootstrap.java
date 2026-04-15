package com.legalassistant.graph;

import org.neo4j.driver.Driver;
import org.neo4j.driver.Session;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * 写入与示例向量库 id 对齐的最小事理图谱（案件—法条—判决），可重复执行。
 * <p>
 * 使用 {@code legal.neo4j.enabled} 与 Neo4j {@link Driver} Bean 一致；
 * 勿用 {@code @ConditionalOnBean(Driver)}，否则可能早于 Driver 注册被跳过。
 */
@Component
@ConditionalOnProperty(prefix = "legal.neo4j", name = "enabled", havingValue = "true")
public class GraphBootstrap {

    private static final Logger log = LoggerFactory.getLogger(GraphBootstrap.class);

    private final Driver driver;

    public GraphBootstrap(Driver driver) {
        this.driver = driver;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void seedDemoGraph(ApplicationReadyEvent event) {
        log.info("Neo4j 示例图：已提交后台线程任务（不阻塞启动）");
        Thread thread = new Thread(this::runMergeInBackground, "neo4j-graph-bootstrap");
        thread.setDaemon(false);
        thread.start();
    }

    private void runMergeInBackground() {
        log.info("Neo4j 示例图写入开始（后台线程）…");
        String cypher = """
                MERGE (c:Case {id: 'case-demo-1'})
                SET c.title = '未签书面劳动合同主张二倍工资争议（示例）'
                MERGE (s82:Statute {id: 'law-labor-82'})
                SET s82.title = '《劳动合同法》第八十二条（二倍工资）'
                MERGE (s10:Statute {id: 'law-labor-10'})
                SET s10.title = '《劳动合同法》第十条（书面合同）'
                MERGE (s27:Statute {id: 'law-mediation-27'})
                SET s27.title = '《劳动争议调解仲裁法》第二十七条（仲裁时效）'
                MERGE (s19:Statute {id: 'law-labor-19'})
                SET s19.title = '《劳动合同法》第十九条（试用期）'
                MERGE (j:Judgment {id: 'jud-demo-1'})
                SET j.title = '示例判决：支持二倍工资差额中可支持部分（演示）'
                MERGE (c)-[:INVOLVES]->(s82)
                MERGE (c)-[:INVOLVES]->(s10)
                MERGE (c)-[:INVOLVES]->(s27)
                MERGE (j)-[:CITES]->(s82)
                MERGE (j)-[:CITES]->(s27)
                """;
        try (Session session = driver.session()) {
            session.executeWrite(tx -> {
                tx.run(cypher);
                return null;
            });
            log.info("Neo4j 示例事理图谱已 MERGE（与向量片段 id 对齐）");
        } catch (Exception e) {
            log.warn("Neo4j 示例图写入失败（可检查 Bolt 地址与账号）：{}", e.getMessage(), e);
        }
    }
}
