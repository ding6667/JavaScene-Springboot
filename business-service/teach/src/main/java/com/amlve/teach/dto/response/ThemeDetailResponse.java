package com.amlve.teach.dto.response;


import lombok.Data;
import lombok.experimental.Accessors;

import com.fasterxml.jackson.databind.JsonNode;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * PPT 主题详情响应
 * <p>
 * 用于前端渲染 PPT 时拉取主题 CSS。
 * 前端按 {@code themeCode + version} 做 localStorage 缓存，
 * version 变化即视为 CSS 已更新。
 */
@Data
@Accessors(chain = true)
public class ThemeDetailResponse implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主题编码，被 teach_ppt_template.theme_code 引用 */
    private String themeCode;

    /** 主题名称，前端展示用（如主题选择器标题） */
    private String name;

    /**
     * 主题版本号
     * <p>
     * CSS 每次变更 +1。前端把它拼进缓存 key（如 {@code ppt-theme:java-default@3}），
     * 不一致时重新拉取。
     */
    private Integer version;

    /** 完整主题令牌（颜色/字体/字号阶/间距） */
    private Map<String, Object> tokens;

    /** 2 页示例 DrawOp（有 sample_json 用它，否则用内置 SampleDeck），供主题选择器即时预览 */
    private List<DeckPreviewResponse.Page> samplePages;

    /** 示例页渲染异常时的提示（samplePages 为空时给出） */
    private String sampleError;

    /** 是否教师自定义：1=是，0=系统预置 */
    private Integer isCustom;

    /** 当前用户是否可编辑 */
    private Boolean editable;

    /** 背景图令牌（可为空） */
    private JsonNode bgImage;

    /** 示例页引用的资产（背景图等） */
    private List<DeckPreviewResponse.AssetRef> assets;

    // ---------------- 可选字段，按需保留 ----------------

    /** 主题外观描述，若前端需要显示在主题卡片上则保留 */
    private String description;

    /** 排序号，若同一份响应还用于渲染主题列表则保留 */
    private Integer sortOrder;
}