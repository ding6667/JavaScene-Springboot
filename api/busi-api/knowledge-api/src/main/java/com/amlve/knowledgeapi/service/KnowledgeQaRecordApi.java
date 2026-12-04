package com.amlve.knowledgeapi.service;

import com.amlve.common.request.Result;
import com.amlve.common.web.feign.FeignConfig;
import com.amlve.knowledgeapi.dto.request.QaRecordSaveRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 问答记录契约：agent-qa 读写 knowledge 的 qa_record。
 */
@FeignClient(name = "knowledge-service", contextId = "knowledgeQaRecordApi",
        path = "/internal/knowledge/qa", configuration = FeignConfig.class)
public interface KnowledgeQaRecordApi {

    @PostMapping("/record/save")
    Result<Long> save(@RequestBody QaRecordSaveRequest request);

    /**
     * 会话在库里的最大轮次，供 agent-qa 在 Redis 计数归零时校正。
     */
    @GetMapping("/record/maxRoundNo")
    Result<Integer> maxRoundNo(@RequestParam("sessionId") String sessionId);
}
