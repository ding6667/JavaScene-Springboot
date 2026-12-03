package com.amlve.teach.ppt.theme;

import lombok.Data;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 主题令牌：颜色/字体/字号阶/间距 + 可选背景图/渐变。
 * 版式渲染器拿到的 token 已由 PptThemeResolver 做过缺省合并与 alpha 合成（颜色一律 6 位 #RRGGBB）。
 */
@Data
public class ThemeToken {

    private Map<String, String> colors = new LinkedHashMap<>();

    private Map<String, String> fonts = new LinkedHashMap<>();

    private Map<String, Double> scale = new LinkedHashMap<>();

    private Map<String, Double> spacing = new LinkedHashMap<>();

    private Meta meta;

    /** 背景渐变（java-uncover），非空时 PageDecorator 产出渐变 RectOp */
    private BgGradient gradient;

    /** 背景图（自定义主题能力），非空时 PageDecorator 在底色之后追加 ImageOp */
    private BgImage bgImage;

    /**
     * 解析标记：JSON 里显式写了 "bgImage": null。
     * 用于区分「未提供 bgImage」与「显式清除背景图」，merge 时后者覆盖前者。
     */
    private boolean bgImageCleared;

    public record Meta(String name, Integer version, String baseThemeCode) {}

    public record BgGradient(String from, String to, double angleDeg) {}

    /** 背景图令牌：assetId 是资产文件名（不含路径），fit/opacity 有缺省值 */
    public record BgImage(String assetId, String fit, Double opacity, Integer width, Integer height) {

        public String fitOrDefault() {
            return fit == null || fit.isBlank() ? "COVER" : fit.toUpperCase(java.util.Locale.ROOT);
        }

        public double opacityOrDefault() {
            return opacity == null ? 1.0 : opacity;
        }

        /** COVER 使用上传时生成的 16:9 裁剪变体，其余使用原图 */
        public String variant() {
            return "COVER".equals(fitOrDefault()) ? "cover" : "origin";
        }

        /** DrawOp 里的逻辑引用：asset:{assetId}@{variant}，origin 省略后缀 */
        public String drawSrc() {
            String v = variant();
            return "origin".equals(v) ? "asset:" + assetId : "asset:" + assetId + "@" + v;
        }
    }

    public String color(String key) {
        return colors.getOrDefault(key, "#000000");
    }

    public String font(String key) {
        return fonts.getOrDefault(key, "Microsoft YaHei");
    }

    public double scale(String key, double fallback) {
        return scale.getOrDefault(key, fallback);
    }

    public double spacing(String key, double fallback) {
        return spacing.getOrDefault(key, fallback);
    }

    public int version() {
        return meta != null && meta.version() != null ? meta.version() : 1;
    }

    /** 是否衬线主题（横向安全系数更保守） */
    public boolean isSerif() {
        String body = font("body").toLowerCase(java.util.Locale.ROOT);
        return body.contains("serif") || body.contains("song") || body.contains("宋");
    }
}
