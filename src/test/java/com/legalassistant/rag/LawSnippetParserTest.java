package com.legalassistant.rag;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

class LawSnippetParserTest {

    @Test
    void nullRows_yieldsEmpty() {
        Set<String> seen = new LinkedHashSet<>();
        assertThat(LawSnippetParser.toSegments(null, seen, "classpath:test.json")).isEmpty();
        assertThat(seen).isEmpty();
    }

    @Test
    void skipsBlankId_andKeepsValid() {
        Set<String> seen = new LinkedHashSet<>();
        var rows = List.of(
                new LawSnippetParser.Row("", "《t》", "正文"),
                new LawSnippetParser.Row("a-1", "《有效》", "内容"));
        var segs = LawSnippetParser.toSegments(rows, seen, "classpath:test.json");
        assertThat(segs).hasSize(1);
        assertThat(seen).containsExactly("a-1");
    }

    @Test
    void duplicateId_skipsSecond() {
        Set<String> seen = new LinkedHashSet<>();
        var rows = List.of(
                new LawSnippetParser.Row("x", "《一》", "甲"),
                new LawSnippetParser.Row("x", "《二》", "乙"));
        var segs = LawSnippetParser.toSegments(rows, seen, "classpath:test.json");
        assertThat(segs).hasSize(1);
        assertThat(segs.get(0).text()).isEqualTo("甲");
        assertThat(seen).containsExactly("x");
    }

    @Test
    void crossCallRespectsGlobalSeenSet() {
        Set<String> seen = new LinkedHashSet<>();
        LawSnippetParser.toSegments(
                List.of(new LawSnippetParser.Row("same", "《一》", "a")),
                seen,
                "a.json");
        var second = LawSnippetParser.toSegments(
                List.of(new LawSnippetParser.Row("same", "《二》", "b")),
                seen,
                "b.json");
        assertThat(second).isEmpty();
    }
}
