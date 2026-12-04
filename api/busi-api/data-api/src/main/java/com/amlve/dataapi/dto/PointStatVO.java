package com.amlve.dataapi.dto;

import lombok.Data;

/**
 * 知识点统计。
 */
@Data
public class PointStatVO {

    private Long pointId;

    private String pointName;

    private Long chapterId;

    private Integer total;

    private Integer correct;

    private Double accuracy;

    private Double mastery;

    private Double weight;

    private Boolean weak;
}
