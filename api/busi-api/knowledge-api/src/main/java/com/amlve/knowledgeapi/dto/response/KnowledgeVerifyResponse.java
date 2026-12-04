package com.amlve.knowledgeapi.dto.response;

import lombok.Data;

import java.util.List;

/**
 * AI 内容校验结果（v2）。
 */
@Data
public class KnowledgeVerifyResponse {

    /** 契约版本，当前 2 */
    private Integer schemaVersion;

    /** LEGACY / V2 */
    private String verifyMode;

    /** MATCH/NOT_MATCH/OUT_OF_SCOPE/INSUFFICIENT_DATA/UNAVAILABLE/ERROR */
    private String verifyStatus;

    /**
     * 是否贴合教材：V2 仅在 MATCH 时为 true；LEGACY 按旧命中率口径。
     */
    private Boolean isMatch;

    /** 关键词命中率，保留两位小数（0.00 ~ 1.00） */
    private Double hitRate;

    /** 知识点覆盖率，保留两位小数（0.00 ~ 1.00） */
    private Double pointCoverage;

    /** 综合分：0.6*命中率 + 0.4*知识点覆盖率 */
    private Double score;

    /** 判定阈值，默认 0.60 */
    private Double threshold;

    /** 本章命中的知识点，最多 10 个 */
    private List<VerifyPointRef> matchedPoints;

    /** 同课程其他章节命中的知识点，最多 10 个 */
    private List<VerifyPointRef> outOfScopePoints;

    /** 命中的教材原文片段，截断 500 字符 */
    private String standardAnswer;

    /** 未命中/超纲提示与修改建议 */
    private String suggestRevision;

    /** OK/LOW_SCORE/CROSS_CHAPTER/INSUFFICIENT_KEYWORDS/NO_CONTENT/VERIFY_DOWN/CHAPTER_NOT_FOUND/PARAM_INVALID */
    private String reasonCode;

    /** 校验数据版本，来自章节/关键词/知识点/原文更新时间 */
    private String dataVersion;
}
