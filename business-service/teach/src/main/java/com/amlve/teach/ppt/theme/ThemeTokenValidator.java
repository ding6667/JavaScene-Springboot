package com.amlve.teach.ppt.theme;

import com.amlve.teach.config.TeachPptProperties;
import com.amlve.teach.dto.response.ThemeIssue;
import com.amlve.teach.ppt.asset.ThemeAssetService;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 主题令牌 + 示例数据的字段级校验。
 * 规则与 theme-token-v1.json 保持同一份：颜色/字体白名单/字号范围/背景图/示例页数；
 * 对比度与「渐变被不透明背景图遮住」只给 warning，不阻断保存。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ThemeTokenValidator {

    private static final Pattern COLOR = Pattern.compile("^#([0-9A-Fa-f]{6}|[0-9A-Fa-f]{8})$");

    private static final Map<String, double[]> SCALE_RANGES = new LinkedHashMap<>();

    static {
        SCALE_RANGES.put("coverTitle", new double[]{28, 56});
        SCALE_RANGES.put("title", new double[]{22, 44});
        SCALE_RANGES.put("subtitle", new double[]{14, 28});
        SCALE_RANGES.put("body", new double[]{14, 24});
        SCALE_RANGES.put("bodySmall", new double[]{12, 20});
        SCALE_RANGES.put("bullet", new double[]{12, 20});
        SCALE_RANGES.put("caption", new double[]{10, 16});
        SCALE_RANGES.put("code", new double[]{10, 18});
    }

    private final TeachPptProperties properties;

    private final ThemeAssetService themeAssetService;

    public record Result(List<ThemeIssue> errors, List<ThemeIssue> warnings, ThemeToken token) {
        public boolean valid() {
            return errors.isEmpty();
        }
    }

    public Result validate(ThemeToken partial, JsonNode sampleJson) {
        List<ThemeIssue> errors = new ArrayList<>();
        List<ThemeIssue> warnings = new ArrayList<>();

        // 颜色：只接受 #RRGGBB / #RRGGBBAA（解析层已归一化 3 位与大小写）
        partial.getColors().forEach((key, value) -> {
            if (value == null || !COLOR.matcher(value).matches()) {
                errors.add(new ThemeIssue("COLOR_INVALID", "colors." + key, "颜色需为 #RRGGBB 或 #RRGGBBAA"));
            }
        });

        // 字体白名单（Nacos 热更新）
        Set<String> allowedFonts = Arrays.stream(properties.getTheme().getFontWhitelist().split(","))
                .map(String::trim).filter(s -> !s.isEmpty()).collect(Collectors.toSet());
        partial.getFonts().forEach((key, value) -> {
            if (value == null || !allowedFonts.contains(value)) {
                errors.add(new ThemeIssue("FONT_NOT_ALLOWED", "fonts." + key, "请从可选字体中选择"));
            }
        });

        // 字号范围：越界直接拒绝，不静默截断
        partial.getScale().forEach((key, value) -> {
            double[] range = SCALE_RANGES.get(key);
            if (range != null && value != null && (value < range[0] || value > range[1])) {
                errors.add(new ThemeIssue("SCALE_OUT_OF_RANGE", "scale." + key,
                        "字号需在 " + (int) range[0] + "~" + (int) range[1] + " 之间"));
            }
        });

        // 背景图
        ThemeToken.BgImage bg = partial.getBgImage();
        if (bg != null) {
            String fit = bg.fitOrDefault();
            if (!"COVER".equals(fit) && !"CONTAIN".equals(fit) && !"FILL".equals(fit)) {
                errors.add(new ThemeIssue("BG_FIT_INVALID", "bgImage.fit", "背景图模式只能是 COVER/CONTAIN/FILL"));
            }
            double opacity = bg.opacityOrDefault();
            if (opacity < 0.05 || opacity > 1.0) {
                errors.add(new ThemeIssue("BG_OPACITY_INVALID", "bgImage.opacity", "透明度需在 0.05~1.00 之间"));
            }
            if (bg.assetId() == null || !themeAssetService.exists(bg.assetId())) {
                errors.add(new ThemeIssue("BG_ASSET_MISSING", "bgImage.assetId", "背景图不存在，请重新上传"));
            }
        }

        ThemeToken merged = ThemeTokenParser.merge(ThemeTokenParser.defaults(), partial);

        // 警告：不透明背景图会让渐变不可见
        if (merged.getGradient() != null && merged.getBgImage() != null
                && merged.getBgImage().opacityOrDefault() >= 0.999) {
            warnings.add(new ThemeIssue("GRADIENT_HIDDEN", "bgImage",
                    "背景图不透明时渐变不可见，建议降低不透明度或移除渐变"));
        }

        // 警告：对比度（WCAG AA：正文 3:1，代码 4.5:1）
        addContrastWarning(warnings, merged, "colors.text", "text", "bg", 3.0);
        addContrastWarning(warnings, merged, "colors.heading", "heading", "bg", 3.0);
        addContrastWarning(warnings, merged, "colors.codeText", "codeText", "codeBg", 4.5);
        addContrastWarning(warnings, merged, "colors.textMuted", "textMuted", "bg", 2.0);

        // 示例稿件：1~3 页 SlideDeck（内容形状由解析层容错）
        if (sampleJson != null && !sampleJson.isNull()) {
            JsonNode slides = sampleJson.isObject() ? sampleJson.path("slides") : null;
            if (slides == null || !slides.isArray() || slides.isEmpty() || slides.size() > 3) {
                errors.add(new ThemeIssue("SAMPLE_INVALID", "sampleJson", "示例稿件需为 1~3 页的 SlideDeck"));
            }
        }
        return new Result(errors, warnings, merged);
    }

    private void addContrastWarning(List<ThemeIssue> warnings, ThemeToken token,
                                    String field, String fgKey, String bgKey, double threshold) {
        double ratio = contrastRatio(token.color(fgKey), token.color(bgKey));
        if (ratio < threshold) {
            warnings.add(new ThemeIssue("CONTRAST_LOW", field,
                    String.format("与背景对比度 %.1f:1，投影时可能看不清", ratio)));
        }
    }

    private double contrastRatio(String fg, String bg) {
        double l1 = luminance(fg);
        double l2 = luminance(bg);
        double lighter = Math.max(l1, l2);
        double darker = Math.min(l1, l2);
        return (lighter + 0.05) / (darker + 0.05);
    }

    private double luminance(String color) {
        if (color == null) {
            return 0;
        }
        String hex = color.startsWith("#") ? color.substring(1) : color;
        if (hex.length() == 8) {
            hex = hex.substring(0, 6);
        }
        if (hex.length() != 6) {
            return 0;
        }
        double[] rgb = new double[]{
                Integer.parseInt(hex.substring(0, 2), 16) / 255.0,
                Integer.parseInt(hex.substring(2, 4), 16) / 255.0,
                Integer.parseInt(hex.substring(4, 6), 16) / 255.0};
        return 0.2126 * channel(rgb[0]) + 0.7152 * channel(rgb[1]) + 0.0722 * channel(rgb[2]);
    }

    private double channel(double value) {
        return value <= 0.03928 ? value / 12.92 : Math.pow((value + 0.055) / 1.055, 2.4);
    }
}
