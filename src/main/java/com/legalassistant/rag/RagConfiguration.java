package com.legalassistant.rag;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.legalassistant.config.LegalApiProperties;

import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore;

@Configuration
@EnableConfigurationProperties({LegalRagProperties.class, LegalApiProperties.class})
public class RagConfiguration {

    private static final Logger log = LoggerFactory.getLogger(RagConfiguration.class);

    @Bean
    InMemoryEmbeddingStore<TextSegment> embeddingStore(LegalRagProperties ragProperties) {
        String file = ragProperties.getEmbeddingStoreFile();
        if (file == null || file.isBlank()) {
            return new InMemoryEmbeddingStore<>();
        }
        Path path = Paths.get(file.trim());
        if (!ragProperties.isBootstrapEnabled() && Files.isRegularFile(path)) {
            log.info("RAG 从持久化文件加载向量索引: {}", path.toAbsolutePath());
            return InMemoryEmbeddingStore.fromFile(path);
        }
        return new InMemoryEmbeddingStore<>();
    }
}
