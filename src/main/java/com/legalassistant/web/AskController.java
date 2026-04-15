package com.legalassistant.web;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.legalassistant.config.LegalApiProperties;
import com.legalassistant.llm.LegalAnswerService;
import com.legalassistant.web.dto.AskRequest;
import com.legalassistant.web.dto.AskResponse;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api")
public class AskController {

    private final LegalAnswerService legalAnswerService;
    private final LegalApiProperties legalApiProperties;

    public AskController(LegalAnswerService legalAnswerService, LegalApiProperties legalApiProperties) {
        this.legalAnswerService = legalAnswerService;
        this.legalApiProperties = legalApiProperties;
    }

    @PostMapping("/ask")
    public AskResponse ask(@Valid @RequestBody AskRequest request) {
        String q = request.question().trim();
        int max = legalApiProperties.getMaxQuestionLength();
        if (q.length() > max) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "问题内容过长（最多 " + max + " 字）");
        }
        return legalAnswerService.answer(q);
    }
}
