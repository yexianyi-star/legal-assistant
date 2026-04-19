package com.legalassistant.rag;

import java.nio.file.Path;

/**
 * 向量索引持久化文件旁路记录片段条数（与 LangChain4j {@code serializeToFile} 配套）。
 */
final class RagEmbeddingPersistencePaths {

    private RagEmbeddingPersistencePaths() {}

    static Path fragmentCountPath(Path embeddingStoreFile) {
        return embeddingStoreFile.resolveSibling(embeddingStoreFile.getFileName() + ".fragcount");
    }
}
