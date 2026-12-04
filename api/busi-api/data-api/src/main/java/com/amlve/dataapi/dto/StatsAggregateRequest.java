package com.amlve.dataapi.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.time.LocalDate;

/**
 * 学情指标聚合请求。
 */
@Data
public class StatsAggregateRequest {

    /** STUDENT / CLASS */
    @NotBlank(message = "scope不能为空")
    private String scope;

    private Long studentId;

    private Long classId;

    private Long chapterId;

    private LocalDate startDate;

    private LocalDate endDate;
}
