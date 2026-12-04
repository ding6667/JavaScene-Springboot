package com.amlve.agentqaapi.service;

import com.amlve.agentqaapi.dto.request.QaAnswerRequest;
import com.amlve.agentqaapi.dto.response.QaTurnResult;
import com.amlve.common.request.Result;
import com.amlve.common.web.feign.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * agent-qa 内部答疑契约：knowledge 调用。
 * <p>
 * 只做 Redis 上下文 + Dify 编排，不落库；落库由 knowledge 负责。
 */
@FeignClient(name = "agent-qa-service", contextId = "qaAnswerApi", path = "/internal/agent/qa",
        configuration = FeignConfig.class)
public interface QaAnswerApi {

    @PostMapping("/turn")
    Result<QaTurnResult> answer(@RequestBody QaAnswerRequest request);
}
