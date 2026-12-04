package com.amlve.knowledgeapi.dto.response;

import lombok.Data;

/**
 * 批量校验的单条结果。
 */
@Data
public class KnowledgeVerifyItemResult {

    private String bizId;

    private KnowledgeVerifyResponse verify;
}
