package com.amlve.dataapi.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;

/**
 * 报告生成请求。
 */
@Data
public class ReportGenerateRequest {

    /** STUDENT / CLASS */
    @NotBlank(message = "scope不能为空")
    private String scope;

    @NotNull(message = "targetId不能为空")
    private Long targetId;

    private Long chapterId;

    private LocalDate startDate;

    private LocalDate endDate;
}
