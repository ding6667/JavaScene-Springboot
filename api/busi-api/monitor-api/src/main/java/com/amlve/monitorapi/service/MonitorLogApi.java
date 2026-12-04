package com.amlve.monitorapi.service;

import com.amlve.common.request.Result;
import com.amlve.common.web.feign.FeignConfig;
import com.amlve.monitorapi.dto.MonitorLogReport;
import jakarta.validation.Valid;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * 监控日志内部契约：各服务异步上报，monitor 负责落库。
 */
@FeignClient(name = "monitor-service", contextId = "monitorLogApi",
        path = "/internal/monitor/log", configuration = FeignConfig.class)
public interface MonitorLogApi {

    @PostMapping("/save")
    Result<Void> save(@Valid @RequestBody MonitorLogReport report);
}
