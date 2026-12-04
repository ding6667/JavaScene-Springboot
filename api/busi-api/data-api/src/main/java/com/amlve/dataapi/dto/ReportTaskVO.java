package com.amlve.dataapi.dto;

import lombok.Data;

/**
 * 报告任务状态。
 */
@Data
public class ReportTaskVO {

    private Long taskId;

    /** 0 待处理 / 1 执行中 / 2 成功 / 3 失败 */
    private Integer status;

    private String errorMsg;

    private Long reportId;
}
