package com.legalassistant.graph;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "legal.neo4j")
public class Neo4jProperties {

    /** 为 false 时不创建 Driver，图谱能力关闭（默认，便于无 Neo4j 环境开发） */
    private boolean enabled = false;

    private String uri = "bolt://localhost:7687";
    private String username = "neo4j";
    private String password = "changeme";

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getUri() {
        return uri;
    }

    public void setUri(String uri) {
        this.uri = uri;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }
}
