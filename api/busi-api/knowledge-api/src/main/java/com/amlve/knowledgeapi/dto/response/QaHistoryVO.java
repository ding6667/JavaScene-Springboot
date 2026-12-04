package com.amlve.knowledgeapi.dto.response;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 问答历史列表项。
 */
@Data
public class QaHistoryVO {

    private Long id;

    private Long chapterId;

    private String sessionId;

    private Integer roundNo;

    private String question;

    private String answer;

    private String knowledgePoints;

    private String referenceText;

    private Integer isTextbookMatch;

    private Integer tokensUsed;

    private Integer responseTime;

    private LocalDateTime createTime;
}
