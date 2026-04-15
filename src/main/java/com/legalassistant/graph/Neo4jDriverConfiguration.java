package com.legalassistant.graph;

import java.util.concurrent.TimeUnit;

import org.neo4j.driver.AuthTokens;
import org.neo4j.driver.Config;
import org.neo4j.driver.Driver;
import org.neo4j.driver.GraphDatabase;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(Neo4jProperties.class)
public class Neo4jDriverConfiguration {

    @Bean(destroyMethod = "close")
    @ConditionalOnProperty(prefix = "legal.neo4j", name = "enabled", havingValue = "true")
    Driver neo4jDriver(Neo4jProperties props) {
        Config config = Config.builder()
                .withConnectionTimeout(20, TimeUnit.SECONDS)
                .withConnectionAcquisitionTimeout(20, TimeUnit.SECONDS)
                .build();
        return GraphDatabase.driver(
                props.getUri(),
                AuthTokens.basic(props.getUsername(), props.getPassword()),
                config);
    }
}
