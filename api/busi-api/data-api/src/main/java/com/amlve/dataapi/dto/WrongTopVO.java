package com.amlve.dataapi.dto;

import lombok.Data;

import java.util.List;

/**
 * 错题 Top 项。
 */
@Data
public class WrongTopVO {

    private Long pointId;

    private Integer wrongCount;

    private List<Long> sampleQuestionIds;
}
