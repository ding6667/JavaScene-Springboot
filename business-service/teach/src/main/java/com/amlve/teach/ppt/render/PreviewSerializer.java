package com.amlve.teach.ppt.render;

import com.amlve.teach.dto.response.DeckPreviewResponse;
import com.amlve.teach.dto.response.ThemeIssue;
import com.amlve.teach.ppt.asset.ThemeAssetService;
import com.amlve.teach.ppt.layout.AssembledDeck;
import com.amlve.teach.ppt.layout.LayoutSpec;
import com.amlve.teach.ppt.model.draw.DrawOp;
import com.amlve.teach.ppt.model.draw.ImageOp;
import com.amlve.teach.ppt.model.draw.RectOp;
import com.amlve.teach.ppt.model.draw.TextOp;
import com.amlve.teach.ppt.model.draw.TextRun;
import com.amlve.teach.ppt.theme.ThemeToken;
import com.amlve.teach.ppt.theme.ThemeTokenParser;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * DrawOp → 前端预览 JSON。数值保留 1 位小数，颜色统一大写 #RRGGBB。
 * 遇到 asset:* 的 ImageOp：解析资产元信息放入 assets；资产缺失则跳过该 op 并记 warning。
 */
@Component
@RequiredArgsConstructor
public class PreviewSerializer {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final ThemeAssetService themeAssetService;

    public DeckPreviewResponse serialize(AssembledDeck assembled, ThemeToken theme, String themeCode) {
        return serialize(assembled, theme, themeCode, new ArrayList<>());
    }

    @SuppressWarnings("unchecked")
    public DeckPreviewResponse serialize(AssembledDeck assembled, ThemeToken theme, String themeCode,
                                         List<ThemeIssue> warnings) {
        DeckPreviewResponse response = new DeckPreviewResponse();
        DeckPreviewResponse.Canvas canvas = new DeckPreviewResponse.Canvas();
        canvas.setWidth(LayoutSpec.CANVAS_W);
        canvas.setHeight(LayoutSpec.CANVAS_H);
        canvas.setUnit("pt");
        response.setCanvas(canvas);
        response.setThemeCode(themeCode);
        response.setThemeTokens(MAPPER.convertValue(ThemeTokenParser.toJsonNode(theme), Map.class));

        Map<String, DeckPreviewResponse.AssetRef> assets = new LinkedHashMap<>();
        List<DeckPreviewResponse.Page> pages = new ArrayList<>();
        for (int i = 0; i < assembled.pages().size(); i++) {
            DeckPreviewResponse.Page page = new DeckPreviewResponse.Page();
            page.setIndex(i + 1);
            List<Map<String, Object>> ops = new ArrayList<>();
            for (DrawOp op : assembled.pages().get(i)) {
                if (op instanceof ImageOp image && ThemeAssetService.isAssetRef(image.src())) {
                    DeckPreviewResponse.AssetRef ref = themeAssetService.describe(image.src());
                    if (ref == null) {
                        warnings.add(new ThemeIssue("ASSET_MISSING", "bgImage",
                                "背景图不存在，已按底色显示"));
                        continue;
                    }
                    assets.putIfAbsent(ref.getSrc(), ref);
                }
                ops.add(serializeOp(op));
            }
            page.setOps(ops);
            pages.add(page);
        }
        response.setPages(pages);
        response.setAssets(new ArrayList<>(assets.values()));
        response.setWarnings(warnings);
        return response;
    }

    private Map<String, Object> serializeOp(DrawOp op) {
        Map<String, Object> map = new LinkedHashMap<>();
        switch (op) {
            case RectOp rect -> {
                map.put("op", "rect");
                putGeometry(map, rect.x(), rect.y(), rect.w(), rect.h());
                putIfNotNull(map, "fill", rect.fill());
                putIfNotNull(map, "stroke", rect.stroke());
                if (rect.strokeWidth() > 0) {
                    map.put("strokeWidth", r1(rect.strokeWidth()));
                }
                if (rect.radius() > 0) {
                    map.put("radius", r1(rect.radius()));
                }
                if (rect.gradient() != null) {
                    Map<String, Object> gradient = new LinkedHashMap<>();
                    gradient.put("x1", r1(rect.gradient().x1()));
                    gradient.put("y1", r1(rect.gradient().y1()));
                    gradient.put("x2", r1(rect.gradient().x2()));
                    gradient.put("y2", r1(rect.gradient().y2()));
                    gradient.put("fillTo", rect.gradient().fillTo());
                    map.put("gradient", gradient);
                }
            }
            case TextOp text -> {
                map.put("op", "text");
                putGeometry(map, text.x(), text.y(), text.w(), text.h());
                List<Map<String, Object>> runs = new ArrayList<>();
                for (TextRun run : text.runs()) {
                    Map<String, Object> runMap = new LinkedHashMap<>();
                    runMap.put("text", run.text());
                    putIfNotNull(runMap, "bold", run.bold());
                    putIfNotNull(runMap, "italic", run.italic());
                    putIfNotNull(runMap, "color", run.color());
                    putIfNotNull(runMap, "mono", run.mono());
                    runs.add(runMap);
                }
                map.put("runs", runs);
                map.put("size", r1(text.size()));
                putIfNotNull(map, "color", text.color());
                map.put("bold", text.bold());
                map.put("align", text.align().name());
                map.put("valign", text.valign().name());
                map.put("fontRole", text.fontRole().name());
                map.put("lineHeight", r2(text.lineHeight()));
                map.put("wrap", text.wrap());
            }
            case ImageOp image -> {
                map.put("op", "image");
                putGeometry(map, image.x(), image.y(), image.w(), image.h());
                map.put("src", image.src());
                if (image.opacity() < 1.0) {
                    map.put("opacity", r2(image.opacity()));
                }
            }
        }
        return map;
    }

    private void putGeometry(Map<String, Object> map, double x, double y, double w, double h) {
        map.put("x", r1(x));
        map.put("y", r1(y));
        map.put("w", r1(w));
        map.put("h", r1(h));
    }

    private void putIfNotNull(Map<String, Object> map, String key, Object value) {
        if (value != null) {
            map.put(key, value);
        }
    }

    private double r1(double value) {
        return Math.round(value * 10) / 10.0;
    }

    private double r2(double value) {
        return Math.round(value * 100) / 100.0;
    }
}
