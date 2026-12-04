package com.amlve.dataapi.dto;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 报告详情。
 */
@Data
public class ReportDetailVO {

    private Long reportId;

    private Long taskId;

    private String scope;

    private Long targetId;

    private Long classId;

    private Long chapterId;

    private LocalDate windowStart;

    private LocalDate windowEnd;

    private Double masterRate;

    private Double correctRate;

    private Integer answerCount;

    private List<PointStatVO> weakPoints;

    private List<TrendPointVO> trend;

    private String learningReport;

    private String interventionSuggest;

    private String source;

    private Integer version;

    private LocalDateTime generatedAt;
}
