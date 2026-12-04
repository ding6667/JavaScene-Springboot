package com.amlve.monitorapi.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 监控日志列表项。
 */
@Data
public class MonitorLogVO {

    private Long id;

    private String serviceName;

    private String operateContent;

    private String requestId;

    private String errorInfo;

    private String level;

    private Long costMs;

    private LocalDateTime createTime;
}
