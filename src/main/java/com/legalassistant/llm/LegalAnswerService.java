package com.legalassistant.llm;



import java.util.ArrayList;

import java.util.LinkedHashSet;

import java.util.List;

import java.util.Objects;

import java.util.Set;



import org.slf4j.Logger;

import org.slf4j.LoggerFactory;

import org.springframework.http.HttpStatus;

import org.springframework.beans.factory.ObjectProvider;

import org.springframework.stereotype.Service;

import org.springframework.web.server.ResponseStatusException;



import com.fasterxml.jackson.databind.ObjectMapper;

import com.legalassistant.graph.GraphQueryService;

import com.legalassistant.llm.dto.LlmStructuredPayload;

import com.legalassistant.rag.RagRetrievalResult;

import com.legalassistant.rag.RagRetrievalService;

import com.legalassistant.web.dto.AskResponse;

import com.legalassistant.web.dto.CitationItem;



import dev.langchain4j.model.chat.ChatLanguageModel;



@Service

public class LegalAnswerService {



    private static final Logger log = LoggerFactory.getLogger(LegalAnswerService.class);



    private static final String JSON_INSTRUCTION = """

            你是面向中国用户的辅助说明工具，仅作信息整理与法条常识性说明，不构成正式法律意见。

            若上文提供了「向量检索到的法规片段」，请优先依据这些片段作答，并在 citations 中引用对应 id/title/snippet。

            若上文提供了「事理图谱关联摘要」，请结合其中的案件—法条—判决关系表述，勿编造摘要中未出现的节点或案号。

            请严格只输出一个 JSON 对象（不要 markdown 代码块、不要前后解释文字），键如下：

            - "answer"：对用户问题的条理清晰的法条与实务要点说明（字符串）。

            - "preliminaryAnalysis"：初步案情分析（字符串），可说明可能涉及的案件—法条—裁判逻辑；若信息不足请明确说明勿编造。

            - "citations"：数组，每项为对象，含 "id"、"title"、"snippet"；应覆盖检索片段中实际用到的条目。

            用户问题：

            """;



    private final ChatLanguageModel chatLanguageModel;

    private final ObjectMapper objectMapper;

    private final ObjectProvider<GraphQueryService> graphQueryProvider;

    private final RagRetrievalService ragRetrievalService;



    public LegalAnswerService(

            ChatLanguageModel chatLanguageModel,

            ObjectMapper objectMapper,

            ObjectProvider<GraphQueryService> graphQueryProvider,

            RagRetrievalService ragRetrievalService) {

        this.chatLanguageModel = chatLanguageModel;

        this.objectMapper = objectMapper;

        this.graphQueryProvider = graphQueryProvider;

        this.ragRetrievalService = ragRetrievalService;

    }



    public AskResponse answer(String question) {

        RagRetrievalResult rag = ragRetrievalService.retrieve(question);

        String graphBlock = summarizeGraph(rag);

        String prompt = buildPrompt(question, rag, graphBlock);

        String raw;

        try {

            raw = chatLanguageModel.generate(prompt);

        } catch (Exception e) {

            log.warn("Ollama 调用失败", e);

            throw new ResponseStatusException(

                    HttpStatus.SERVICE_UNAVAILABLE,

                    "无法连接大模型服务（请确认本机 Ollama 已启动，且模型 qwen2.5:7b 可用）：" + e.getMessage());

        }

        AskResponse parsed = parseStructured(raw);

        return new AskResponse(

                parsed.answer(),

                mergeCitations(rag.citations(), parsed.citations()),

                parsed.preliminaryAnalysis());

    }



    private String summarizeGraph(RagRetrievalResult rag) {

        GraphQueryService g = graphQueryProvider.getIfAvailable();

        if (g == null) {

            return "";

        }

        List<String> ids = rag.citations().stream()

                .map(CitationItem::id)

                .filter(Objects::nonNull)

                .toList();

        return g.summarizeSubgraph(ids);

    }



    private String buildPrompt(String question, RagRetrievalResult rag, String graphBlock) {

        StringBuilder sb = new StringBuilder();

        sb.append(JSON_INSTRUCTION);

        if (!rag.contextBlock().isBlank()) {

            sb.append("【向量检索到的法规片段】\n").append(rag.contextBlock()).append("\n\n");

        }

        if (graphBlock != null && !graphBlock.isBlank()) {

            sb.append("【事理图谱关联摘要（案件—法条—判决，示例数据）】\n")

                    .append(graphBlock)

                    .append("\n\n");

        }

        sb.append("用户问题：\n").append(question);

        return sb.toString();

    }



    private static List<CitationItem> mergeCitations(List<CitationItem> rag, List<CitationItem> fromModel) {

        List<CitationItem> out = new ArrayList<>();

        Set<String> seen = new LinkedHashSet<>();

        for (CitationItem c : rag) {

            if (c.id() != null && seen.add(c.id())) {

                out.add(c);

            }

        }

        if (fromModel != null) {

            for (CitationItem c : fromModel) {

                if (c.id() != null && seen.add(c.id())) {

                    out.add(c);

                }

            }

        }

        return List.copyOf(out);

    }



    private AskResponse parseStructured(String raw) {

        String cleaned = stripCodeFence(raw);

        try {

            LlmStructuredPayload p = objectMapper.readValue(cleaned, LlmStructuredPayload.class);

            String answer = blankToDefault(p.answer(), raw);

            String analysis = blankToDefault(p.preliminaryAnalysis(), "");

            List<CitationItem> citations = p.citations() != null ? p.citations() : List.of();

            return new AskResponse(answer, citations, analysis);

        } catch (Exception e) {

            log.debug("JSON 解析失败，使用回退文本: {}", e.getMessage());

            String hint = "【提示】模型未返回可解析的 JSON，以下为原文。可尝试缩短问题或重试。";

            return new AskResponse(

                    raw.trim(),

                    List.of(),

                    hint);

        }

    }



    private static String blankToDefault(String value, String fallback) {

        if (value == null || value.isBlank()) {

            return fallback;

        }

        return value;

    }



    private static String stripCodeFence(String raw) {

        String s = raw.trim();

        if (!s.startsWith("```")) {

            return s;

        }

        int firstNl = s.indexOf('\n');

        if (firstNl > 0) {

            s = s.substring(firstNl + 1);

        }

        int fence = s.lastIndexOf("```");

        if (fence >= 0) {

            s = s.substring(0, fence);

        }

        return s.trim();

    }

}

