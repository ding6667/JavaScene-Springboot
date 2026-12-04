package com.amlve.studyapi.dto.response;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 学习进度查询结果。
 */
@Data
public class StudyProgressDTO {

    private Long userId;

    private Long chapterId;

    /** 0~100 */
    private Integer progressRate;

    /** 秒 */
    private Integer studyDuration;

    private LocalDateTime lastStudyTime;

    /** 0/1 */
    private Integer isCompleted;
}
