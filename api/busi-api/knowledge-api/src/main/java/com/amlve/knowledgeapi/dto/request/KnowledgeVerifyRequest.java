package com.amlve.knowledgeapi.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * AI 内容校验请求
 * <p>
 * 供六大智能体（备课、出题、批改等）与教师侧调用：把 AI 生成内容与该章教材原文比对，
 * 判断是否贴合教材。
 */
@Data
public class KnowledgeVerifyRequest {

    /**
     * 校验归属章节
     */
    @NotNull(message = "章节ID不能为空")
    private Long chapterId;

    /**
     * 待校验的 AI 生成内容（教案 / 出题 / 批改解析等）
     */
    @NotBlank(message = "待校验内容不能为空")
    private String aiAnswer;

    /** 调用方：AGENT_CODE/AGENT_PREPARE/AGENT_QUESTION/AGENT_SCORE/AGENT_QA/TEACHER_UI */
    @Size(max = 32, message = "caller不能超过32个字符")
    private String caller;

    /** HIGH/MEDIUM/LOW；为空时 knowledge 走 LEGACY 兼容口径 */
    @Size(max = 16, message = "riskLevel不能超过16个字符")
    private String riskLevel;

    /** 链路 ID；为空时取 MDC requestId */
    @Size(max = 64, message = "traceId不能超过64个字符")
    private String traceId;
}
