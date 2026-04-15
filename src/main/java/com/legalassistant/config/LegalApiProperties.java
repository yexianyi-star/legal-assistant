package com.legalassistant.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@ConfigurationProperties(prefix = "legal.api")
@Validated
public class LegalApiProperties {

    /** 法律咨询问题最大长度（字），与前端 maxlength 对齐 */
    @Min(100)
    @Max(50_000)
    private int maxQuestionLength = 4000;

    public int getMaxQuestionLength() {
        return maxQuestionLength;
    }

    public void setMaxQuestionLength(int maxQuestionLength) {
        this.maxQuestionLength = maxQuestionLength;
    }
}
