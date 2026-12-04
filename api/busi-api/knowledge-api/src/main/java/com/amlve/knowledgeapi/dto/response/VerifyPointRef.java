package com.amlve.knowledgeapi.dto.response;

import lombok.Data;

/**
 * 校验命中的知识点引用。
 */
@Data
public class VerifyPointRef {

    private Long pointId;

    private String name;
}
