package com.amlve.studyapi.service;

import com.amlve.common.request.Result;
import com.amlve.common.web.feign.FeignConfig;
import com.amlve.studyapi.dto.request.ProgressQueryRequest;
import com.amlve.studyapi.dto.response.StudyProgressDTO;
import jakarta.validation.Valid;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.List;

/**
 * 学习进度内部契约：teach 按班级批量查询。
 */
@FeignClient(name = "study-service", contextId = "studyProgressApi",
        path = "/internal/study/progress", configuration = FeignConfig.class)
public interface StudyProgressApi {

    @PostMapping("/listByUserIds")
    Result<List<StudyProgressDTO>> listProgressByUserIds(@Valid @RequestBody ProgressQueryRequest request);

    @PostMapping("/getByUser")
    Result<List<StudyProgressDTO>> getByUser(@Valid @RequestBody ProgressQueryRequest request);
}
