package com.amlve.studyapi.dto.response;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 刷题明细 DWD 记录。
 */
@Data
public class PracticeRecordDwdDTO {

    private Long id;

    private Long userId;

    private Long questionId;

    private Long chapterId;

    private String practiceMode;

    private Integer isCorrect;

    private Integer score;

    private Integer attemptCount;

    private Integer duration;

    private Long runRecordId;

    private LocalDateTime submitTime;

    private LocalDateTime updateTime;

    private Integer deleted;
}
