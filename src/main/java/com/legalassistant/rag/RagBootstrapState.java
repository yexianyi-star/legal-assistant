package com.legalassistant.rag;

import org.springframework.stereotype.Component;

/**
 * 记录启动时法规片段灌库结果，供只读状态接口展示。
 */
@Component
public class RagBootstrapState {

    private volatile int fragmentCount;

    public void markIngested(int count) {
        this.fragmentCount = count;
    }

    public int getFragmentCount() {
        return fragmentCount;
    }
}
