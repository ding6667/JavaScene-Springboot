package com.amlve.studyapi.service;

import com.amlve.common.request.Result;
import com.amlve.common.web.feign.FeignConfig;
import com.amlve.studyapi.dto.resquest.ProgrammingJudgeRequest;
import com.amlve.studyapi.dto.response.ProgrammingJudgeResponse;
import jakarta.validation.Valid;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "study-service", contextId = "studyProgramming",
        path = "/internal/study/programming", configuration = FeignConfig.class)
public interface StudyProgramming {

    /**
     * 作业场景：exam 把编程题提交转给 study 判题
     * 【exam 调】作业批改时，编程题交给 study 跑用例判分
     */
    @PostMapping("/judge")
    Result<ProgrammingJudgeResponse> judgeProgramming(@Valid @RequestBody ProgrammingJudgeRequest request);
}
