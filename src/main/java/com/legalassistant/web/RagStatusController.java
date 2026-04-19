package com.legalassistant.web;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.legalassistant.rag.LegalRagProperties;
import com.legalassistant.rag.RagBootstrapState;
import com.legalassistant.web.dto.RagStatusResponse;

@RestController
@RequestMapping("/api")
public class RagStatusController {

    private final LegalRagProperties ragProperties;
    private final RagBootstrapState ragBootstrapState;

    public RagStatusController(LegalRagProperties ragProperties, RagBootstrapState ragBootstrapState) {
        this.ragProperties = ragProperties;
        this.ragBootstrapState = ragBootstrapState;
    }

    @GetMapping("/rag/status")
    public RagStatusResponse status() {
        int resourceCount = 1 + ragProperties.getAdditionalKnowledgeResources().size();
        List<String> additional = List.copyOf(ragProperties.getAdditionalKnowledgeResources());
        return new RagStatusResponse(
                ragProperties.getKnowledgeResource(),
                ragBootstrapState.getFragmentCount(),
                ragProperties.isBootstrapEnabled(),
                resourceCount,
                additional,
                ragProperties.getEmbeddingStoreFile(),
                ragBootstrapState.getBootstrapError());
    }
}
