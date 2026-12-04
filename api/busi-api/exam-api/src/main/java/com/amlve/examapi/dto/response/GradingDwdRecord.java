package com.amlve.examapi.dto.response;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 批改明细 DWD 记录。
 */
@Data
public class GradingDwdRecord {

    private Long taskId;

    private Long homeworkId;

    private Long userId;

    private Integer studentScore;

    private Integer totalScore;

    private List<ScoreItem> scoreDetail;

    private LocalDateTime updateTime;

    private Integer deleted;

    @Data
    public static class ScoreItem {
        private Long questionId;
        private Integer score;
        private Integer fullScore;
        private Integer overrideScore;
    }
}
