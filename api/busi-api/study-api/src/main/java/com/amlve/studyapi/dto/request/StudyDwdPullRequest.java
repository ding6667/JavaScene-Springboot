package com.amlve.studyapi.dto.request;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * DWD 增量拉取请求：按 (update_time, id) 游标。
 */
@Data
public class StudyDwdPullRequest {

    private LocalDateTime sinceTime;

    private Long lastId;

    private Integer limit;
}
