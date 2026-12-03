package com.amlve.teach.dto.response;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.Data;

import java.util.List;

@Data
public class ThemeBriefResponse {
    private String themeCode;
    private String name;
    private String version;

    /** 3 个代表色（bg/accent/surface），供列表色卡 */
    private List<String> swatch;

    /** 是否教师自定义：1=是，0=系统预置 */
    private Integer isCustom;

    /** 当前用户是否可编辑（仅本人的自定义主题为 true） */
    private Boolean editable;

    /** 背景图令牌（可为空） */
    private JsonNode bgImage;
}
