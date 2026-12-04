package com.amlve.knowledgeapi.service;

import com.amlve.common.request.Result;
import com.amlve.common.web.feign.FeignConfig;
import com.amlve.knowledgeapi.dto.request.PointIdsRequest;
import com.amlve.knowledgeapi.dto.response.KnowledgePointBriefDTO;
import jakarta.validation.Valid;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * 知识点批量查询契约：data-service 使用。
 */
@FeignClient(name = "knowledge-service", contextId = "knowledgePointApi",
        path = "/internal/knowledge/point", configuration = FeignConfig.class)
public interface KnowledgePointApi {

    @PostMapping("/listByChapter")
    Result<List<KnowledgePointBriefDTO>> listByChapter(@RequestParam("chapterId") Long chapterId);

    @PostMapping("/listByIds")
    Result<List<KnowledgePointBriefDTO>> listByIds(@Valid @RequestBody PointIdsRequest request);
}
