package com.legalassistant.llm;



import java.time.Instant;

import java.util.ArrayList;

import java.util.LinkedHashSet;

import java.util.List;

import java.util.Objects;

import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;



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
    private static final String ANALYSIS_FALLBACK_NO_GRAPH = "当前未检索到足够的事理图谱关联信息，以下分析仅基于法规片段与一般法律常识，建议补充案件事实后再判断。";
    private static final String GRAPH_EMPTY_HINT = "【事理图谱关联摘要】当前未命中可用的案件—法条—判决关联信息，请在 preliminaryAnalysis 中明确说明信息不足，不得编造具体案号、判决结果或节点关系。\n\n";
    private static final Pattern LAW_REF_PATTERN = Pattern.compile("《[^》]+》第[^（）\\s，。；、]*条");



    private static final String JSON_INSTRUCTION = """

            你是面向中国用户的辅助说明工具，仅作信息整理与法条常识性说明，不构成正式法律意见。

            若上文提供了「向量检索到的法规片段」，请优先依据这些片段作答，并在 citations 中引用对应 id/title/snippet。

            若上文提供了「事理图谱关联摘要」，请结合其中的案件—法条—判决关系表述，勿编造摘要中未出现的节点或案号。

            不得超出已给出的法规片段与图谱摘要做“绝对性法律结论”（如“必然胜诉”“一定无需承担任何责任”）；若信息不足，请明确写出“需结合事实进一步判断”。

            引用法条时，条文主题必须与论断一致；若现有片段无法支撑该论断，请明确写“依据当前片段无法确定”，不要错配法条。

            当结论涉及“是否需要赔偿/承担责任”时，必须补充一句：仍需结合劳动合同约定、实际损失证据及争议处理结果综合判断。

            answer 与 preliminaryAnalysis 中提及的法条或条款，必须来自 citations 中已出现的条目；不得新增 citations 之外的法条编号或标题。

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

        AskResponse parsed = parseStructured(raw, question);
        List<CitationItem> mergedCitations = mergeCitations(rag.citations(), parsed.citations());
        String answer = sanitizeTextByCitations(parsed.answer(), mergedCitations, true);
        String analysis = normalizeAnalysis(parsed.preliminaryAnalysis(), graphBlock);
        analysis = sanitizeTextByCitations(analysis, mergedCitations, false);

        return new AskResponse(

                question,

                answer,

                mergedCitations,

                analysis,

                graphBlock == null ? "" : graphBlock,

                Instant.now());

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

        } else {

            sb.append(GRAPH_EMPTY_HINT);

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

        // 若 RAG 已命中，优先以检索结果为准，避免模型补充“漂移引用”。
        if (!out.isEmpty()) {
            return List.copyOf(out);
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



    private AskResponse parseStructured(String raw, String question) {

        String cleaned = stripCodeFence(raw);

        try {

            LlmStructuredPayload p = objectMapper.readValue(cleaned, LlmStructuredPayload.class);

            String answer = blankToDefault(p.answer(), raw);

            String analysis = blankToDefault(p.preliminaryAnalysis(), "");

            List<CitationItem> citations = p.citations() != null ? p.citations() : List.of();

            return new AskResponse(question, answer, citations, analysis, "", null);

        } catch (Exception e) {

            log.debug("JSON 解析失败，使用回退文本: {}", e.getMessage());

            String hint = "【提示】模型未返回可解析的 JSON，以下为原文。可尝试缩短问题或重试。";

            return new AskResponse(

                    question,

                    raw.trim(),

                    List.of(),

                    hint,

                    "",

                    null);

        }

    }



    private static String blankToDefault(String value, String fallback) {

        if (value == null || value.isBlank()) {

            return fallback;

        }

        return value;

    }



    private static String normalizeAnalysis(String analysis, String graphBlock) {

        if (analysis != null && !analysis.isBlank()) {

            return analysis;

        }

        if (graphBlock == null || graphBlock.isBlank()) {

            return ANALYSIS_FALLBACK_NO_GRAPH;

        }

        return "";

    }

    private static String sanitizeTextByCitations(String text, List<CitationItem> citations, boolean appendHint) {

        if (text == null || text.isBlank() || citations == null || citations.isEmpty()) {
            return text;
        }
        Set<String> allowed = new LinkedHashSet<>();
        for (CitationItem c : citations) {
            if (c == null || c.title() == null) {
                continue;
            }
            Matcher m = LAW_REF_PATTERN.matcher(c.title());
            while (m.find()) {
                allowed.add(m.group());
            }
        }
        if (allowed.isEmpty()) {
            return text;
        }

        Matcher matcher = LAW_REF_PATTERN.matcher(text);
        StringBuffer sb = new StringBuffer();
        boolean replaced = false;
        while (matcher.find()) {
            String ref = matcher.group();
            if (allowed.contains(ref)) {
                matcher.appendReplacement(sb, Matcher.quoteReplacement(ref));
            } else {
                replaced = true;
                matcher.appendReplacement(sb, Matcher.quoteReplacement("相关条款"));
            }
        }
        matcher.appendTail(sb);
        if (replaced && appendHint) {
            sb.append("\n\n【提示】已自动移除未出现在引用列表中的条款编号表述。");
        }
        return sb.toString();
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

