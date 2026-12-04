package com.amlve.studyapi.service;

import com.amlve.common.request.Result;
import com.amlve.common.web.feign.FeignConfig;
import com.amlve.studyapi.dto.response.ClassStatisticsResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "study-service", contextId = "studyStatisticsService",
        path = "/internal/study/stats", configuration = FeignConfig.class)
public interface StudyStatisticsService {

    /**
     * 获取班级学习统计数据（总人数 + 平均进度）
     *
     * @param classId 班级ID
     * @return 班级统计数据
     */
    @PostMapping("/class")
    Result<ClassStatisticsResponse> getClassStatistics(@RequestParam("classId") Long classId);
}
