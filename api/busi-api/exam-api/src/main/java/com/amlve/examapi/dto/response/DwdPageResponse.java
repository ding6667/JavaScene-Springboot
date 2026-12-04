package com.amlve.examapi.dto.response;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * DWD 增量拉取响应。
 */
@Data
public class DwdPageResponse<T> {

    private List<T> records;

    private LocalDateTime nextWatermark;

    private Long nextLastId;

    private Boolean hasMore;
}
