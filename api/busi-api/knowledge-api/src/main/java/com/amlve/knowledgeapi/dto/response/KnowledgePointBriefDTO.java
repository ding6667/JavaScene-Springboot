package com.amlve.knowledgeapi.dto.response;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 知识点简要信息：data-service 学情统计用。
 */
@Data
public class KnowledgePointBriefDTO {

    private Long pointId;

    private Long chapterId;

    private String name;

    private Integer difficulty;

    private String pageRef;

    private Integer pageOrder;

    /** 无配置时为 1.00 */
    private BigDecimal weight;
}
