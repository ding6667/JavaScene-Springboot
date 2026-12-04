package com.amlve.knowledgeapi.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 知识库结构化检索请求。
 */
@Data
public class KnowledgeQueryRequest {

    @NotNull(message = "章节ID不能为空")
    private Long chapterId;

    @NotBlank(message = "关键词不能为空")
    @Size(max = 100, message = "关键词不能超过100个字符")
    private String keyword;

    /** concept/syntax/example/exercise */
    private String knowledgeType;
}
