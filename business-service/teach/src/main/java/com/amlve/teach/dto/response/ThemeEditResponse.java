package com.amlve.teach.dto.response;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.Data;

import java.util.List;

/** 主题编辑态：tokens 为与默认令牌合并后的全量，sampleJson 为原文（null=用内置示例） */
@Data
public class ThemeEditResponse {

    private String themeCode;

    private String name;

    private String description;

    private Integer version;

    private Integer isCustom;

    private Boolean editable;

    private String baseThemeCode;

    private JsonNode tokens;

    private JsonNode sampleJson;

    private List<DeckPreviewResponse.AssetRef> assets;

    private String updatedAt;
}
