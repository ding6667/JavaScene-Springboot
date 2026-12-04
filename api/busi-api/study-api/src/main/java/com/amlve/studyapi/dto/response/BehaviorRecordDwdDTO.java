package com.amlve.studyapi.dto.response;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 学习行为 DWD 记录。
 */
@Data
public class BehaviorRecordDwdDTO {

    private Long id;

    private Long userId;

    private String behaviorType;

    private Long chapterId;

    private Long questionId;

    private Integer duration;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    private Integer deleted;
}
