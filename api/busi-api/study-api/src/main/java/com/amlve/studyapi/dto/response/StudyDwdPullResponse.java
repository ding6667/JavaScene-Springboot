package com.amlve.studyapi.dto.response;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * DWD 增量拉取响应。
 */
@Data
public class StudyDwdPullResponse<T> {

    private List<T> records;

    private LocalDateTime nextWatermark;

    private Long nextLastId;

    private Boolean hasMore;
}
