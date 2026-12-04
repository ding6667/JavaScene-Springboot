package com.amlve.examapi.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 学情 DWD 增量拉取请求：按 (update_time, id) 游标。
 */
@Data
public class DwdPullRequest {

    /** 为空按 1970-01-01T00:00:00 处理 */
    private LocalDateTime sinceTime;

    private Long lastId;

    @Min(value = 1, message = "limit需在1~500之间")
    @Max(value = 500, message = "limit需在1~500之间")
    private Integer limit;
}
