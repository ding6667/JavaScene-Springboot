package com.amlve.dataapi.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 报告列表项。
 */
@Data
public class ReportSummaryVO {

    private Long reportId;

    private Long taskId;

    private String scope;

    private Long targetId;

    private Long chapterId;

    private Double masterRate;

    private Double correctRate;

    private String source;

    private Integer version;

    private LocalDateTime generatedAt;
}
