package com.amlve.agentqa.controller;

import com.amlve.agentqaapi.dto.request.QaAnswerRequest;
import com.amlve.agentqaapi.dto.response.QaTurnResult;
import com.amlve.agentqaapi.service.QaAgent;
import com.amlve.agentqaapi.service.QaAnswerApi;
import com.amlve.common.request.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * QaAnswerApi 的 HTTP 提供端：knowledge 同步答疑时调用。
 * <p>
 * 本服务只做 Redis 上下文 + Dify 编排，不落库。
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/internal/agent/qa")
public class QaTurnApiController implements QaAnswerApi {

    private final QaAgent qaAgent;

    @Override
    public Result<QaTurnResult> answer(QaAnswerRequest request) {
        return Result.success(qaAgent.answerTurn(request));
    }
}
