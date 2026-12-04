package com.amlve.knowledgeapi.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 批量教材校验请求：单次最多 50 条。
 */
@Data
public class KnowledgeVerifyBatchRequest {

    @NotEmpty(message = "校验条目不能为空")
    @Size(max = 50, message = "单次最多校验50条")
    @Valid
    private List<Item> items;

    @NotBlank(message = "caller不能为空")
    private String caller;

    /** HIGH/MEDIUM/LOW */
    @NotBlank(message = "riskLevel不能为空")
    private String riskLevel;

    private String traceId;

    @Data
    public static class Item {

        @NotBlank(message = "bizId不能为空")
        @Size(max = 64, message = "bizId不能超过64个字符")
        private String bizId;

        @NotNull(message = "章节ID不能为空")
        private Long chapterId;

        @NotBlank(message = "待校验内容不能为空")
        private String aiAnswer;
    }
}
