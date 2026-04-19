package com.legalassistant.rag;

import org.springframework.stereotype.Component;

/**
 * 记录启动时法规片段灌库结果，供只读状态接口展示。
 */
@Component
public class RagBootstrapState {

    private volatile int fragmentCount;
    private volatile String bootstrapError = "";

    public void markIngested(int count) {
        this.fragmentCount = count;
        this.bootstrapError = "";
    }

    public void markError(String bootstrapError) {
        this.bootstrapError = bootstrapError != null ? bootstrapError : "";
    }

    public int getFragmentCount() {
        return fragmentCount;
    }

    public String getBootstrapError() {
        return bootstrapError;
    }
}
