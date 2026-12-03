package com.amlve.agentprepareapi.service;


import com.amlve.agentprepareapi.dto.request.PrepareGenerateRequest;
import com.amlve.agentprepareapi.dto.response.PrepareResponse;
import com.amlve.common.request.Result;
import com.amlve.common.web.feign.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * 备课智能体契约。
 * <p>
 * 入参整体走 JSON 请求体（request + material）：七类素材含大段中文与 JSON 数组，
 * 作为查询参数会超过 Tomcat 请求行/头大小上限，直接 400。
 */
@FeignClient(name = "agent-prepare-service", path = "/internal/agent/prepare", configuration = FeignConfig.class)
public interface PrepareAgentClient {

    /**
     * 生成备课材料
     *
     * @param body 备课请求（含章节ID、五个开关）+ 七类素材
     * @return 备课结果（含教案、PPT 草稿、重难点、作业、实验）
     */
    @PostMapping("/generate")
    Result<PrepareResponse> generate(@RequestBody PrepareGenerateRequest body);
}
