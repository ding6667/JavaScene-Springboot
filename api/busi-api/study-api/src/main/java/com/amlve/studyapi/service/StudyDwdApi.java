package com.amlve.studyapi.service;

import com.amlve.common.request.Result;
import com.amlve.common.web.feign.FeignConfig;
import com.amlve.studyapi.dto.request.StudyDwdPullRequest;
import com.amlve.studyapi.dto.response.BehaviorRecordDwdDTO;
import com.amlve.studyapi.dto.response.CodeRunRecordDwdDTO;
import com.amlve.studyapi.dto.response.PracticeRecordDwdDTO;
import com.amlve.studyapi.dto.response.StudyDwdPullResponse;
import jakarta.validation.Valid;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * 学情 DWD 三路增量拉取契约：data-service 调用。
 */
@FeignClient(name = "study-service", contextId = "studyDwdApi",
        path = "/internal/study/dwd", configuration = FeignConfig.class)
public interface StudyDwdApi {

    @PostMapping("/practice/pull")
    Result<StudyDwdPullResponse<PracticeRecordDwdDTO>> pullPractice(@Valid @RequestBody StudyDwdPullRequest request);

    @PostMapping("/code-run/pull")
    Result<StudyDwdPullResponse<CodeRunRecordDwdDTO>> pullCodeRun(@Valid @RequestBody StudyDwdPullRequest request);

    @PostMapping("/behavior/pull")
    Result<StudyDwdPullResponse<BehaviorRecordDwdDTO>> pullBehavior(@Valid @RequestBody StudyDwdPullRequest request);
}
