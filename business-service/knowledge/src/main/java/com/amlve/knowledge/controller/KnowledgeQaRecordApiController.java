package com.amlve.knowledge.controller;

import com.amlve.common.request.Result;
import com.amlve.knowledge.service.KnowledgeQaService;
import com.amlve.knowledgeapi.dto.request.QaRecordSaveRequest;
import com.amlve.knowledgeapi.service.KnowledgeQaRecordApi;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * KnowledgeQaRecordApi 的 HTTP 提供端：agent-qa 流式结束后调用。
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/internal/knowledge/qa")
public class KnowledgeQaRecordApiController implements KnowledgeQaRecordApi {

    private final KnowledgeQaService knowledgeQaService;

    @Override
    public Result<Long> save(QaRecordSaveRequest request) {
        return knowledgeQaService.saveRecord(request);
    }

    @Override
    public Result<Integer> maxRoundNo(String sessionId) {
        return Result.success(knowledgeQaService.maxRoundNo(sessionId));
    }
}
