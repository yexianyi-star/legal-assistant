package com.legalassistant.web.dto;

import jakarta.validation.constraints.NotBlank;

public record AskRequest(
        @NotBlank(message = "问题内容不能为空")
        String question) {
}
