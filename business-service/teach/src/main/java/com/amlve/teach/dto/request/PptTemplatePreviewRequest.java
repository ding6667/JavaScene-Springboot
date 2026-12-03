package com.amlve.teach.dto.request;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.Data;

/** 模板骨架预览：骨架 + 主题（可叠加未保存令牌） */
@Data
public class PptTemplatePreviewRequest {

    private Long templateId;

    private String structureMd;

    private String themeCode;

    private JsonNode tokens;
}
