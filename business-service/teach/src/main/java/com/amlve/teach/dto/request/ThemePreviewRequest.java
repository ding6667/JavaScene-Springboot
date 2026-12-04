package com.amlve.teach.dto.request;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.Data;

/** 未保存令牌的实时预览请求 */
@Data
public class ThemePreviewRequest {

    /** 合并基底主题编码（可空；自定义主题仅本人可见） */
    private String themeCode;

    /** 新建草稿的基底（themeCode 为空时使用） */
    private String baseThemeCode;

    /** 未保存令牌（允许部分） */
    private JsonNode tokens;

    /** 自定义示例稿件；为空时用主题已保存的 sample_json，再为空用内置 SampleDeck */
    private JsonNode sampleJson;

    /** 1~3，默认 2 */
    private Integer maxPages;
}
