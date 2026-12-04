package com.amlve.teach.dto.response;

import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * PPT 在线预览响应。canvas 单位 pt；pages[].ops 为 DrawOp 序列。
 * assets 告诉前端本份 pages 里哪些 image src 需要预取（bgImage 等），
 * warnings 用于「资产缺失已降级」等非阻断提示。
 */
@Data
public class DeckPreviewResponse {

    private Canvas canvas;

    private String themeCode;

    private Map<String, Object> themeTokens;

    private List<AssetRef> assets;

    private List<ThemeIssue> warnings;

    private List<Page> pages;

    @Data
    public static class Canvas {
        private double width;
        private double height;
        private String unit;
    }

    @Data
    public static class Page {
        private int index;
        private List<Map<String, Object>> ops;
    }

    /** 资产引用：src 为 DrawOp 里的逻辑引用，url 需带鉴权头用 axios 拉取 */
    @Data
    public static class AssetRef {
        private String src;
        private String url;
        private int width;
        private int height;
        private String contentType;
    }
}
