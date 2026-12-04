package com.amlve.knowledgeapi.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * qa_record 落库请求：agent-qa 流式结束后调用 knowledge。
 */
@Data
public class QaRecordSaveRequest {

    @NotNull(message = "用户ID不能为空")
    private Long userId;

    private Long chapterId;

    @NotBlank(message = "会话ID不能为空")
    @Size(max = 64, message = "会话ID不能超过64个字符")
    private String sessionId;

    @NotNull(message = "轮次不能为空")
    @Min(value = 1, message = "轮次必须大于等于1")
    private Integer roundNo;

    @NotBlank(message = "问题不能为空")
    private String question;

    @NotBlank(message = "回答不能为空")
    private String answer;

    private String difyMessageId;

    @Min(value = 0, message = "tokensUsed不能为负数")
    private Integer tokensUsed;

    @Min(value = 0, message = "responseTime不能为负数")
    private Integer responseTime;
}
