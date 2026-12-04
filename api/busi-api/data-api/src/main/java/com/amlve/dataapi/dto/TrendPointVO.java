package com.amlve.dataapi.dto;

import lombok.Data;

/**
 * 正确率趋势点。
 */
@Data
public class TrendPointVO {

    /** 如 2026-W46 */
    private String bucket;

    private Double accuracy;
}
