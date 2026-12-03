package com.amlve.teach.ppt.theme;

import com.amlve.teach.config.TeachPptProperties;
import com.amlve.teach.mapper.TeachPptThemeMapper;
import com.amlve.teach.tableEnt.TeachPptTheme;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * themeCode → ThemeToken。token_json 是唯一令牌源；为空时回落默认令牌并记 warn。
 * <p>
 * 类名不能叫 ThemeResolver：Spring MVC 的 DispatcherServlet 会按固定 Bean 名
 * "themeResolver" 查找 {@code org.springframework.web.servlet.ThemeResolver}，
 * 同名但类型不符会导致首次请求时 Context 初始化失败。
 * 出口统一做缺省深合并与 8 位颜色 alpha 合成，版式渲染器拿到的颜色一律 6 位。
 * 本地缓存 60s（主题修改最迟 1 分钟生效；预览缓存 key 含主题版本，版本变化自然失效）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PptThemeResolver {

    private static final long CACHE_TTL_MILLIS = 60_000;

    private final TeachPptThemeMapper teachPptThemeMapper;

    private final TeachPptProperties properties;

    private final ConcurrentHashMap<String, CachedTheme> cache = new ConcurrentHashMap<>();

    private record CachedTheme(ThemeToken token, long loadedAt) {}

    public ThemeToken resolve(String themeCode) {
        return load(themeCode).token();
    }

    public String defaultThemeCode() {
        return properties.getDefaultTheme();
    }

    /** 主题令牌修改后主动失效本地缓存 */
    public void evict(String themeCode) {
        if (themeCode != null) {
            cache.remove(themeCode);
        }
    }

    private CachedTheme load(String themeCode) {
        String code = StringUtils.hasText(themeCode) ? themeCode : properties.getDefaultTheme();
        CachedTheme cached = cache.get(code);
        long now = System.currentTimeMillis();
        if (cached != null && now - cached.loadedAt() < CACHE_TTL_MILLIS) {
            return cached;
        }
        CachedTheme loaded = doLoad(code);
        cache.put(code, loaded);
        return loaded;
    }

    private CachedTheme doLoad(String code) {
        TeachPptTheme theme = null;
        try {
            theme = teachPptThemeMapper.selectOne(new LambdaQueryWrapper<TeachPptTheme>()
                    .eq(TeachPptTheme::getThemeCode, code)
                    .eq(TeachPptTheme::getIsActive, 1));
        } catch (Exception e) {
            log.warn("主题查询异常，按默认令牌渲染: themeCode={}, cause={}", code, e.getMessage());
        }
        ThemeToken partial = new ThemeToken();
        if (theme == null) {
            log.warn("主题 [{}] 不存在或已停用，按默认令牌渲染", code);
        } else if (StringUtils.hasText(theme.getTokenJson())) {
            partial = ThemeTokenParser.fromJson(theme.getTokenJson());
        } else {
            log.warn("主题 [{}] 缺少 token_json，按默认令牌渲染", code);
        }
        ThemeToken merged = ThemeTokenParser.merge(ThemeTokenParser.defaults(), partial);
        if (theme != null) {
            // 版本以 DB 为准（缓存 key / 前端失效都依赖它），保留派生来源
            String baseThemeCode = partial.getMeta() != null ? partial.getMeta().baseThemeCode() : null;
            merged.setMeta(new ThemeToken.Meta(theme.getName(),
                    theme.getVersion() == null ? 1 : theme.getVersion(), baseThemeCode));
        }
        compositeAlpha(merged);
        return new CachedTheme(merged, System.currentTimeMillis());
    }

    /**
     * 8 位 #RRGGBBAA 与当前 bg 做 alpha 合成（out = fg×a + bg×(1−a)），
     * 预览与 pptx 使用同一合成结果；bg 自身带 alpha 时先与白色合成。
     */
    private void compositeAlpha(ThemeToken token) {
        Map<String, String> colors = token.getColors();
        String bg = colors.getOrDefault("bg", "#FFFFFF");
        if (bg.length() == 9) {
            bg = composite(bg, "#FFFFFF");
            colors.put("bg", bg);
        }
        Map<String, String> resolved = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : colors.entrySet()) {
            String value = entry.getValue();
            resolved.put(entry.getKey(), value != null && value.length() == 9 ? composite(value, bg) : value);
        }
        colors.clear();
        colors.putAll(resolved);
        if (token.getGradient() != null) {
            ThemeToken.BgGradient gradient = token.getGradient();
            String from = gradient.from().length() == 9 ? composite(gradient.from(), bg) : gradient.from();
            String to = gradient.to().length() == 9 ? composite(gradient.to(), bg) : gradient.to();
            token.setGradient(new ThemeToken.BgGradient(from, to, gradient.angleDeg()));
        }
    }

    private String composite(String fg8, String bg6) {
        int[] fg = rgb(fg8.substring(1, 7));
        int alpha = Integer.parseInt(fg8.substring(7, 9), 16);
        int[] bg = rgb(bg6.startsWith("#") ? bg6.substring(1, 7) : bg6.substring(0, 6));
        double a = alpha / 255.0;
        int r = (int) Math.round(fg[0] * a + bg[0] * (1 - a));
        int g = (int) Math.round(fg[1] * a + bg[1] * (1 - a));
        int b = (int) Math.round(fg[2] * a + bg[2] * (1 - a));
        return String.format("#%02X%02X%02X", r, g, b);
    }

    private int[] rgb(String hex) {
        return new int[]{
                Integer.parseInt(hex.substring(0, 2), 16),
                Integer.parseInt(hex.substring(2, 4), 16),
                Integer.parseInt(hex.substring(4, 6), 16)
        };
    }
}
