package com.amlve.studyapi.dto.request;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

/**
 * 学习进度批量查询请求。
 */
@Data
public class ProgressQueryRequest {

    @NotEmpty(message = "用户ID列表不能为空")
    private List<Long> userIds;

    /** 为空表示全部章节 */
    private Long chapterId;
}
