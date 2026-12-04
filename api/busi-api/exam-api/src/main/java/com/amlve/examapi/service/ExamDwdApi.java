package com.amlve.examapi.service;

import com.amlve.common.request.Result;
import com.amlve.common.web.feign.FeignConfig;
import com.amlve.examapi.dto.request.DwdPullRequest;
import com.amlve.examapi.dto.response.DwdPageResponse;
import com.amlve.examapi.dto.response.GradingDwdRecord;
import com.amlve.examapi.dto.response.WrongDwdRecord;
import jakarta.validation.Valid;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * 学情 DWD 两路增量拉取契约：data-service 调用。
 */
@FeignClient(name = "exam-service", contextId = "examDwdApi",
        path = "/internal/exam/dwd", configuration = FeignConfig.class)
public interface ExamDwdApi {

    @PostMapping("/grading/pull")
    Result<DwdPageResponse<GradingDwdRecord>> pullGrading(@Valid @RequestBody DwdPullRequest request);

    @PostMapping("/wrong/pull")
    Result<DwdPageResponse<WrongDwdRecord>> pullWrong(@Valid @RequestBody DwdPullRequest request);
}
