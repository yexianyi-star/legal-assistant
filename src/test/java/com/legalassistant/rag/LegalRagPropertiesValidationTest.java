package com.legalassistant.rag;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

/**
 * legal.rag.top-k / min-score 边界与非法配置（US-301 / US-302；与 application.yml 注释一致）。
 */
class LegalRagPropertiesValidationTest {

    private static Validator validator;

    @BeforeAll
    static void beforeAll() {
        ValidatorFactory factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @Test
    void defaults_areValid() {
        assertThat(violations(new LegalRagProperties())).isEmpty();
    }

    @Test
    void topK_boundary_1_and_100_valid() {
        LegalRagProperties p = new LegalRagProperties();
        p.setTopK(1);
        assertThat(violations(p)).isEmpty();
        p.setTopK(100);
        assertThat(violations(p)).isEmpty();
    }

    @Test
    void topK_belowMin_invalid() {
        LegalRagProperties p = new LegalRagProperties();
        p.setTopK(0);
        assertThat(violations(p)).isNotEmpty();
    }

    @Test
    void topK_aboveMax_invalid() {
        LegalRagProperties p = new LegalRagProperties();
        p.setTopK(101);
        assertThat(violations(p)).isNotEmpty();
    }

    @Test
    void minScore_boundary_0_and_1_valid() {
        LegalRagProperties p = new LegalRagProperties();
        p.setMinScore(0.0);
        assertThat(violations(p)).isEmpty();
        p.setMinScore(1.0);
        assertThat(violations(p)).isEmpty();
    }

    @Test
    void minScore_outOfRange_invalid() {
        LegalRagProperties low = new LegalRagProperties();
        low.setMinScore(-0.01);
        assertThat(violations(low)).isNotEmpty();

        LegalRagProperties high = new LegalRagProperties();
        high.setMinScore(1.01);
        assertThat(violations(high)).isNotEmpty();
    }

    @Test
    void blankKnowledgeResource_invalid() {
        LegalRagProperties p = new LegalRagProperties();
        p.setKnowledgeResource("   ");
        assertThat(violations(p)).isNotEmpty();
    }

    private static Set<ConstraintViolation<LegalRagProperties>> violations(LegalRagProperties p) {
        return validator.validate(p);
    }
}
