package com.amlve.teach.ppt.theme;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.extern.slf4j.Slf4j;

import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * ThemeToken ⇄ JSON，缺省值深合并。
 * DB token_json 与 resources/ppt/theme/default-token.json 深合并，缺项用默认值补，
 * 新增 token 字段不需要迁移存量主题。
 */
@Slf4j
public final class ThemeTokenParser {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static volatile ThemeToken defaultToken;

    private ThemeTokenParser() {
    }

    /** 兜底主题（classpath 加载一次） */
    public static ThemeToken defaults() {
        if (defaultToken == null) {
            synchronized (ThemeTokenParser.class) {
                if (defaultToken == null) {
                    try (InputStream in = ThemeTokenParser.class.getResourceAsStream("/ppt/theme/default-token.json")) {
                        if (in == null) {
                            throw new IllegalStateException("缺少 /ppt/theme/default-token.json");
                        }
                        defaultToken = fromJson(MAPPER.readTree(in));
                    } catch (Exception e) {
                        log.error("默认主题令牌加载失败，使用内置兜底", e);
                        defaultToken = builtinFallback();
                    }
                }
            }
        }
        return defaultToken;
    }

    /** JSON → 部分 ThemeToken（只含 JSON 里出现的项） */
    public static ThemeToken fromJson(JsonNode root) {
        ThemeToken token = new ThemeToken();
        if (root == null || !root.isObject()) {
            return token;
        }
        readStringMap(root.path("colors"), token.getColors(), true);
        readStringMap(root.path("fonts"), token.getFonts(), false);
        readDoubleMap(root.path("scale"), token.getScale());
        readDoubleMap(root.path("spacing"), token.getSpacing());
        JsonNode meta = root.path("meta");
        if (meta.isObject()) {
            token.setMeta(new ThemeToken.Meta(
                    meta.hasNonNull("name") ? meta.get("name").asText() : null,
                    meta.hasNonNull("version") ? meta.get("version").asInt(1) : 1,
                    meta.hasNonNull("baseThemeCode") ? meta.get("baseThemeCode").asText() : null));
        }
        JsonNode gradient = root.path("gradient");
        if (gradient.isObject() && gradient.hasNonNull("from") && gradient.hasNonNull("to")) {
            token.setGradient(new ThemeToken.BgGradient(
                    normalizeColor(gradient.get("from").asText()),
                    normalizeColor(gradient.get("to").asText()),
                    gradient.hasNonNull("angle") ? gradient.get("angle").asDouble(135) : 135));
        }
        // bgImage：显式 null 表示清除背景图；缺字段表示未提供
        if (root.has("bgImage")) {
            JsonNode bg = root.get("bgImage");
            if (bg.isNull()) {
                token.setBgImageCleared(true);
            } else if (bg.isObject()) {
                String assetId = bg.hasNonNull("assetId") ? bg.get("assetId").asText() : null;
                if (assetId != null && !assetId.isBlank()) {
                    token.setBgImage(new ThemeToken.BgImage(
                            assetId,
                            bg.hasNonNull("fit") ? bg.get("fit").asText() : null,
                            bg.hasNonNull("opacity") ? bg.get("opacity").asDouble() : null,
                            bg.hasNonNull("width") ? bg.get("width").asInt() : null,
                            bg.hasNonNull("height") ? bg.get("height").asInt() : null));
                }
            }
        }
        return token;
    }

    public static ThemeToken fromJson(String json) {
        try {
            return fromJson(MAPPER.readTree(json));
        } catch (Exception e) {
            log.warn("主题令牌 JSON 解析失败，按空令牌处理: {}", e.getMessage());
            return new ThemeToken();
        }
    }

    /** 深合并：override 非空项覆盖 base，返回新对象 */
    public static ThemeToken merge(ThemeToken base, ThemeToken override) {
        ThemeToken merged = new ThemeToken();
        merged.getColors().putAll(base.getColors());
        merged.getColors().putAll(override.getColors());
        merged.getFonts().putAll(base.getFonts());
        merged.getFonts().putAll(override.getFonts());
        merged.getScale().putAll(base.getScale());
        merged.getScale().putAll(override.getScale());
        merged.getSpacing().putAll(base.getSpacing());
        merged.getSpacing().putAll(override.getSpacing());
        merged.setMeta(override.getMeta() != null ? override.getMeta() : base.getMeta());
        merged.setGradient(override.getGradient() != null ? override.getGradient() : base.getGradient());
        if (override.isBgImageCleared()) {
            merged.setBgImage(null);
        } else {
            merged.setBgImage(override.getBgImage() != null ? override.getBgImage() : base.getBgImage());
        }
        return merged;
    }

    /** 序列化为 JSON 节点（接口返回用） */
    public static ObjectNode toJsonNode(ThemeToken token) {
        ObjectNode root = MAPPER.createObjectNode();
        ObjectNode colors = root.putObject("colors");
        token.getColors().forEach(colors::put);
        ObjectNode fonts = root.putObject("fonts");
        token.getFonts().forEach(fonts::put);
        ObjectNode scale = root.putObject("scale");
        token.getScale().forEach(scale::put);
        ObjectNode spacing = root.putObject("spacing");
        token.getSpacing().forEach(spacing::put);
        if (token.getMeta() != null) {
            ObjectNode meta = root.putObject("meta");
            if (token.getMeta().name() != null) {
                meta.put("name", token.getMeta().name());
            }
            meta.put("version", token.version());
            if (token.getMeta().baseThemeCode() != null) {
                meta.put("baseThemeCode", token.getMeta().baseThemeCode());
            }
        }
        if (token.getGradient() != null) {
            ObjectNode gradient = root.putObject("gradient");
            gradient.put("from", token.getGradient().from());
            gradient.put("to", token.getGradient().to());
            gradient.put("angle", token.getGradient().angleDeg());
        }
        if (token.getBgImage() != null) {
            ThemeToken.BgImage bg = token.getBgImage();
            ObjectNode bgNode = root.putObject("bgImage");
            bgNode.put("assetId", bg.assetId());
            bgNode.put("fit", bg.fitOrDefault());
            bgNode.put("opacity", bg.opacityOrDefault());
            if (bg.width() != null) {
                bgNode.put("width", bg.width());
            }
            if (bg.height() != null) {
                bgNode.put("height", bg.height());
            }
        }
        return root;
    }

    /** 颜色统一大写；8 位保留 alpha 由 PptThemeResolver 出口合成 */
    public static String normalizeColor(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim();
        if (!value.startsWith("#")) {
            return value;
        }
        String hex = value.substring(1);
        if (hex.length() == 3) {
            StringBuilder expanded = new StringBuilder(6);
            for (char c : hex.toCharArray()) {
                expanded.append(c).append(c);
            }
            hex = expanded.toString();
        }
        return "#" + hex.toUpperCase(Locale.ROOT);
    }

    private static void readStringMap(JsonNode node, Map<String, String> target, boolean color) {
        if (!node.isObject()) {
            return;
        }
        node.fields().forEachRemaining(entry -> {
            if (entry.getValue().isTextual()) {
                String value = entry.getValue().asText();
                target.put(entry.getKey(), color ? normalizeColor(value) : value);
            }
        });
    }

    private static void readDoubleMap(JsonNode node, Map<String, Double> target) {
        if (!node.isObject()) {
            return;
        }
        node.fields().forEachRemaining(entry -> {
            if (entry.getValue().isNumber()) {
                target.put(entry.getKey(), entry.getValue().asDouble());
            }
        });
    }

    private static ThemeToken builtinFallback() {
        ThemeToken token = new ThemeToken();
        Map<String, String> colors = new LinkedHashMap<>();
        colors.put("bg", "#FFFFFF");
        colors.put("surface", "#F4F6F9");
        colors.put("accent", "#1A56A0");
        colors.put("accentSoft", "#E8F0FA");
        colors.put("heading", "#1A56A0");
        colors.put("text", "#333333");
        colors.put("textMuted", "#888888");
        colors.put("border", "#D0D7DE");
        colors.put("codeBg", "#2D2D2D");
        colors.put("codeText", "#F8F8F2");
        colors.put("tableHeaderBg", "#1A56A0");
        colors.put("tableHeaderText", "#FFFFFF");
        colors.put("danger", "#C7254E");
        colors.put("success", "#1E8E5A");
        token.setColors(colors);
        token.getFonts().put("heading", "Microsoft YaHei");
        token.getFonts().put("body", "Microsoft YaHei");
        token.getFonts().put("mono", "Consolas");
        token.getScale().put("coverTitle", 40d);
        token.getScale().put("title", 30d);
        token.getScale().put("subtitle", 20d);
        token.getScale().put("body", 18d);
        token.getScale().put("bodySmall", 16d);
        token.getScale().put("bullet", 15d);
        token.getScale().put("caption", 12d);
        token.getScale().put("code", 13d);
        token.getSpacing().put("marginX", 64d);
        token.getSpacing().put("titleTop", 44d);
        token.getSpacing().put("contentTop", 100d);
        token.getSpacing().put("bulletGap", 8d);
        token.getSpacing().put("lineHeight", 1.4);
        token.setMeta(new ThemeToken.Meta("Java标准教学主题", 1, null));
        return token;
    }
}