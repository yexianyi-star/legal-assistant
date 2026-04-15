package com.legalassistant.rag;

import java.util.List;

import com.legalassistant.web.dto.CitationItem;

/** 向量检索得到的法规上下文与引用列表（RAG 管线输出，供编排层拼 prompt）。 */
public record RagRetrievalResult(String contextBlock, List<CitationItem> citations) {}
