package com.amlve.dataapi.service;

import com.amlve.common.request.Result;
import com.amlve.common.web.feign.FeignConfig;
import com.amlve.dataapi.dto.ReportDetailVO;
import com.amlve.dataapi.dto.ReportGenerateRequest;
import com.amlve.dataapi.dto.ReportTaskVO;
import jakarta.validation.Valid;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * 学情报告内部契约：生成任务、详情、任务状态。
 */
@FeignClient(name = "data-service", contextId = "dataReportApi",
        path = "/internal/data", configuration = FeignConfig.class)
public interface DataReportApi {

    @PostMapping("/report/generate")
    Result<Long> generate(@Valid @RequestBody ReportGenerateRequest request);

    @GetMapping("/report/{reportId}")
    Result<ReportDetailVO> getReport(@PathVariable("reportId") Long reportId);

    @GetMapping("/task/{taskId}")
    Result<ReportTaskVO> getTask(@PathVariable("taskId") Long taskId);
}
