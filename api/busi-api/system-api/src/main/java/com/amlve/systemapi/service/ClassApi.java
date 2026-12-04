package com.amlve.systemapi.service;

import com.amlve.common.request.Result;
import com.amlve.common.web.feign.FeignConfig;
import com.amlve.systemapi.dto.api.ClassBriefDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 班级查询内部契约：data-service / teach 使用。
 */
@FeignClient(name = "system-service", contextId = "classApi",
        path = "/internal/system/class", configuration = FeignConfig.class)
public interface ClassApi {

    @PostMapping("/getClassBrief")
    Result<ClassBriefDTO> getClassBrief(@RequestParam("classId") Long classId);
}
