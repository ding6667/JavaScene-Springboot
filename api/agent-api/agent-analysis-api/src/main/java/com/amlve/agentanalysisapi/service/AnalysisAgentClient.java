package com.amlve.agentanalysisapi.service;

import com.amlve.agentanalysisapi.dto.ReportDraft;
import com.amlve.agentanalysisapi.dto.StatsPayload;
import com.amlve.common.request.Result;
import com.amlve.common.web.feign.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * 学情智能体内部契约：data-service 调用，agent-analysis 提供。
 * <p>
 * 本契约不涉及任何持久化；智能体只负责把 StatsPayload 交给 Dify 并返回 ReportDraft。
 */
@FeignClient(name = "agent-analysis-service", contextId = "analysisAgentClient",
        path = "/internal/agent/analysis", configuration = FeignConfig.class)
public interface AnalysisAgentClient {

    @PostMapping("/report/generate")
    Result<ReportDraft> generate(@RequestBody StatsPayload payload);
}
