package com.amlve.knowledgeapi.dto.response;

import lombok.Data;

import java.util.List;

/**
 * 知识库结构化检索结果。
 */
@Data
public class KnowledgeQueryVO {

    private Long pointId;

    private Long chapterId;

    private String pointName;

    private String definition;

    private String pageRef;

    private String source;

    private String easyError;

    private List<String> codeCases;

    private String snippet;

    private Integer contentType;

    private Integer page;
}
