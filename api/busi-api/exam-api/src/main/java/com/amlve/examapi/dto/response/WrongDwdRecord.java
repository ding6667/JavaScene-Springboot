package com.amlve.examapi.dto.response;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 错题 DWD 记录。
 */
@Data
public class WrongDwdRecord {

    private Long id;

    private Long userId;

    private Long snapshotId;

    private Long questionId;

    private Integer source;

    private Integer wrongCount;

    private Integer mastered;

    private LocalDateTime lastWrongTime;

    private LocalDateTime updateTime;

    private Integer deleted;
}
