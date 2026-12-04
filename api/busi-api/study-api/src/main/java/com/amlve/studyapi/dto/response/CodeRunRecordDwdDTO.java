package com.amlve.studyapi.dto.response;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 判题明细 DWD 记录。
 */
@Data
public class CodeRunRecordDwdDTO {

    private Long id;

    private Long userId;

    private Long questionId;

    private Long chapterId;

    /** 原样返回的 JSON 数组字符串，如 ["变量","循环"] */
    private String knowledgePoints;

    private Integer judgeResult;

    private String judgeStatus;

    private Integer passedCount;

    private Integer totalCount;

    private Integer runDuration;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    private Integer deleted;
}
