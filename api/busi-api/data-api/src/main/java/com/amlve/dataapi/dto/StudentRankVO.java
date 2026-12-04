package com.amlve.dataapi.dto;

import lombok.Data;

/**
 * 学生掌握率排行项。
 */
@Data
public class StudentRankVO {

    private Long studentId;

    private String studentName;

    private Double masterRate;

    private Integer answerCount;
}
