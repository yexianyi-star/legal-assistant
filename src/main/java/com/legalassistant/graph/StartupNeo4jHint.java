package com.legalassistant.graph;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * 启动结束时打印 Neo4j 是否启用，避免误以为“卡在 RAG 日志后无输出”。
 */
@Component
public class StartupNeo4jHint {

    private static final Logger log = LoggerFactory.getLogger(StartupNeo4jHint.class);

    private final Neo4jProperties neo4jProperties;

    public StartupNeo4jHint(Neo4jProperties neo4jProperties) {
        this.neo4jProperties = neo4jProperties;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        if (neo4jProperties.isEnabled()) {
            log.info("Neo4j 已启用，uri={}，user={}；示例图 MERGE 在后台执行，成功或失败见 GraphBootstrap 日志",
                    neo4jProperties.getUri(),
                    neo4jProperties.getUsername());
        } else {
            log.info("Neo4j 未启用（legal.neo4j.enabled=false），事理图谱关闭；需要时请改为 true 并配置 bolt://虚拟机IP:7687 与密码");
        }
    }
}
