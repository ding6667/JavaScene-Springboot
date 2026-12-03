package com.amlve.teach.ppt.text;

import com.amlve.teach.config.TeachPptProperties;
import com.amlve.teach.ppt.model.draw.TextOp;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.awt.Font;
import java.awt.font.FontRenderContext;
import java.io.InputStream;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 字体度量：打包思源黑体 + java.awt.Font。字号语义即 pt，FontRenderContext 恒等变换，
 * getStringBounds 结果与 PowerPoint 排版单位一致，全链路无 DPI 换算。
 * <p>
 * 关键取舍：度量用打包字体（服务器上有确定结果），输出字体名用主题 token（PowerPoint
 * 在用户机器上解析）。等宽度量按 0.6em/字符解析计算（Consolas 实际 0.55em，偏保守），
 * CJK 字符按 1em，不依赖第二份字体文件。
 */
@Slf4j
@Component
public class FontMetricsProvider {

    private static final FontRenderContext FRC = new FontRenderContext(null, true, true);

    /** 等宽字体每字符_advance 相对字号的比例（Consolas≈0.55，取 0.6 保守） */
    private static final double MONO_ADVANCE_RATIO = 0.6;

    private final Font baseFont;

    private final ConcurrentHashMap<Long, Font> fontCache = new ConcurrentHashMap<>();

    public FontMetricsProvider(TeachPptProperties properties) {
        System.setProperty("java.awt.headless", "true");
        Font loaded = null;
        String resource = properties.getFontResource();
        String path = resource.startsWith("classpath:") ? resource.substring("classpath:".length()) : resource;
        try (InputStream in = FontMetricsProvider.class.getResourceAsStream(path)) {
            if (in != null) {
                loaded = Font.createFont(Font.TRUETYPE_FONT, in);
            }
        } catch (Exception e) {
            log.warn("打包字体加载失败，降级逻辑字体度量: {}", e.getMessage());
        }
        if (loaded == null) {
            log.warn("打包字体缺失，降级 SansSerif 逻辑字体，度量误差略大");
            loaded = new Font(Font.SANS_SERIF, Font.PLAIN, 12);
        }
        this.baseFont = loaded;
    }

    /** 文本宽度（pt）。role=MONO 或 mono=true 走等宽解析度量 */
    public double width(String text, double sizePt, TextOp.FontRole role, boolean bold, boolean mono) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        if (mono || role == TextOp.FontRole.MONO) {
            return monoWidth(text, sizePt);
        }
        Font font = font(sizePt, bold);
        return font.getStringBounds(text, FRC).getWidth();
    }

    /** 等宽度量：ASCII 0.6em，CJK/全角 1em */
    public double monoWidth(String text, double sizePt) {
        double width = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            width += isWide(c) ? sizePt : sizePt * MONO_ADVANCE_RATIO;
        }
        return width;
    }

    public static boolean isWide(char c) {
        return c >= 0x1100 && (c <= 0x115F || c == 0x2329 || c == 0x232A
                || (c >= 0x2E80 && c <= 0xA4CF) || (c >= 0xAC00 && c <= 0xD7A3)
                || (c >= 0xF900 && c <= 0xFAFF) || (c >= 0xFE30 && c <= 0xFE4F)
                || (c >= 0xFF00 && c <= 0xFF60) || (c >= 0xFFE0 && c <= 0xFFE6)
                || (c >= 0x20000 && c <= 0x3FFFD));
    }

    private Font font(double sizePt, boolean bold) {
        int style = bold ? Font.BOLD : Font.PLAIN;
        long key = ((long) style << 32) | (long) (sizePt * 2);
        return fontCache.computeIfAbsent(key, k -> baseFont.deriveFont(style, (float) sizePt));
    }
}