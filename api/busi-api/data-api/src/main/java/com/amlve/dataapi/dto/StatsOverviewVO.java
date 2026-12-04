package com.amlve.dataapi.dto;

import lombok.Data;

import java.util.List;

/**
 * 学情概览。
 */
@Data
public class StatsOverviewVO {

    private Boolean dataReady;

    private Double masterRate;

    private Double correctRate;

    private Integer answerCount;

    private Integer activeDays;

    private Integer studentCount;

    private List<PointStatVO> points;

    private List<TrendPointVO> trend;

    private List<StudentRankVO> weakStudents;

    private List<WrongTopVO> wrongTop;
}
