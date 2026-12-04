package com.amlve.dataapi.service;

import com.amlve.common.request.Result;
import com.amlve.common.web.feign.FeignConfig;
import com.amlve.dataapi.dto.StatsAggregateRequest;
import com.amlve.dataapi.dto.StatsOverviewVO;
import jakarta.validation.Valid;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * 学情指标查询内部契约。
 */
@FeignClient(name = "data-service", contextId = "dataQueryApi",
        path = "/internal/data/stats", configuration = FeignConfig.class)
public interface DataQueryApi {

    @PostMapping("/aggregate")
    Result<StatsOverviewVO> aggregate(@Valid @RequestBody StatsAggregateRequest request);
}
