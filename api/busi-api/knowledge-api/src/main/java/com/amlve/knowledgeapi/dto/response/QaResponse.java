package com.amlve.knowledgeapi.dto.response;

import lombok.Data;

import java.util.List;

/**
 * 答疑结果（knowledge 对外返回）。
 */
@Data
public class QaResponse {

    private String answer;

    private List<String> references;

    private Boolean isTextbookMatch;

    private Double hitRate;

    private String knowledgePoints;

    private String sessionId;

    private Integer roundNo;
}
