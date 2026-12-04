package com.amlve.knowledge.controller;

import com.amlve.agentqaapi.dto.request.QARequest;
import com.amlve.agentqaapi.dto.request.QaHistoryQueryRequest;
import com.amlve.agentqaapi.dto.response.QAResponse;
import com.amlve.agentqaapi.dto.response.QaHistoryVO;
import com.amlve.common.request.PageResult;
import com.amlve.common.request.Result;
import com.amlve.common.utils.SecurityUtils;
import com.amlve.knowledge.service.KnowledgeQaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 答疑对外的同步入口与历史查询。
 * <p>
 * 分层整改后由 knowledge 提供：问答记录与教材校验都在本服务，
 * 只有 Dify 编排与 SSE 流式边缘留在 agent-qa。
 */
@Slf4j
@RestController
@RequestMapping("/api/qa")
@RequiredArgsConstructor
@PreAuthorize("hasRole('STUDENT')")
public class KnowledgeQaController {

    private final KnowledgeQaService knowledgeQaService;

    @PostMapping("/ask")
    public Result<QAResponse> ask(@Valid @RequestBody QARequest request) {
        Long userId = SecurityUtils.getUserId();
        log.info("学生提问: userId={}, sessionId={}, chapterId={}",
                userId, request.getSessionId(), request.getChapterId());
        return knowledgeQaService.ask(userId, request);
    }

    @GetMapping("/history")
    public Result<PageResult<QaHistoryVO>> history(QaHistoryQueryRequest request) {
        Long userId = SecurityUtils.getUserId();
        return knowledgeQaService.history(userId, request);
    }
}
