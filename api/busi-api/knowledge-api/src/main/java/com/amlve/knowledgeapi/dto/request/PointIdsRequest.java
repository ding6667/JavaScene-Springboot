package com.amlve.knowledgeapi.dto.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 知识点批量查询请求。
 */
@Data
public class PointIdsRequest {

    @NotEmpty(message = "知识点ID列表不能为空")
    @Size(max = 500, message = "单次最多查询500个知识点")
    private List<Long> pointIds;
}
