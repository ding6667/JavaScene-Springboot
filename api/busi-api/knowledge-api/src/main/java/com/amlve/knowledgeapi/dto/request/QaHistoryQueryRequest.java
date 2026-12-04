package com.amlve.knowledgeapi.dto.request;

import lombok.Data;

/**
 * 问答历史分页查询条件。
 */
@Data
public class QaHistoryQueryRequest {

    private Long chapterId;

    private String sessionId;

    private Integer pageNum = 1;

    private Integer pageSize = 10;
}
