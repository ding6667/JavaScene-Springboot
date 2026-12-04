package com.amlve.monitorapi.dto;

import lombok.Data;

/**
 * 智能体调用统计结果。
 */
@Data
public class AgentCallStatsVO {

    private String serviceName;

    private Long callCount;

    private Long failCount;

    private Double avgCostMs;
}
