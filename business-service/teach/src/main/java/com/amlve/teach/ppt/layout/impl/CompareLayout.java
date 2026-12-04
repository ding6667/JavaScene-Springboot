package com.amlve.teach.ppt.layout.impl;

import com.amlve.teach.ppt.layout.LayoutRenderer;
import com.amlve.teach.ppt.layout.LayoutSupport;
import com.amlve.teach.ppt.layout.PageContent;
import com.amlve.teach.ppt.layout.RenderContext;
import com.amlve.teach.ppt.model.Block;
import com.amlve.teach.ppt.model.LayoutType;
import com.amlve.teach.ppt.model.Slide;
import com.amlve.teach.ppt.model.draw.DrawOp;
import com.amlve.teach.ppt.model.draw.RectOp;
import com.amlve.teach.ppt.model.draw.TextOp;
import com.amlve.teach.ppt.theme.ThemeToken;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 对比：双栏要点或 3~4 列表格 + 结论条。
 * 栏标题优先从主标题「A vs B / A 与 B」拆分，拆不出用「要点一/要点二」。
 */
@Component
@RequiredArgsConstructor
public class CompareLayout implements LayoutRenderer {

    private final LayoutSupport support;

    @Override
    public LayoutType layout() {
        return LayoutType.COMPARE;
    }

    @Override
    public List<PageContent> render(Slide slide, ThemeToken theme, RenderContext ctx) {
        Block.TableBlock table = null;
        List<Block.BulletItem> left = List.of();
        List<Block.BulletItem> right = List.of();
        String conclusion = null;
        for (Block block : slide.getBlocks()) {
            switch (block) {
                case Block.TableBlock b -> table = b;
                case Block.BulletBlock b -> {
                    if (left.isEmpty()) {
                        left = b.items();
                    } else {
                        right = b.items();
                    }
                }
                case Block.QuoteBlock b -> conclusion = b.text();
                default -> { }
            }
        }
        List<DrawOp> ops = new ArrayList<>(support.title(slide, theme, true));
        if (table != null) {
            double rowH = Math.min(40, (316 - 32) / Math.max(1, table.rows().size()));
            ops.addAll(support.table(64, 108, 832, table.headers(), table.rows(), 32, rowH, theme));
        } else {
            String[] titles = columnTitles(slide.getTitle());
            ops.add(RectOp.of(64, 108, 400, 316, theme.color("surface")));
            ops.add(RectOp.of(496, 108, 400, 316, theme.color("surface")));
            ops.addAll(support.fitText(88, 120, 352, 32, titles[0],
                    theme.scale("subtitle", 20), 14, theme.color("accent"),
                    TextOp.FontRole.HEADING, 1.2, true, theme));
            ops.addAll(support.fitText(520, 120, 352, 32, titles[1],
                    theme.scale("subtitle", 20), 14, theme.color("accent"),
                    TextOp.FontRole.HEADING, 1.2, true, theme));
            ops.addAll(support.bullets(left, 88, 164, 352, 34,
                    theme.scale("bullet", 15), theme, 4));
            ops.addAll(support.bullets(right, 520, 164, 352, 34,
                    theme.scale("bullet", 15), theme, 4));
        }
        if (conclusion != null) {
            for (DrawOp op : support.fitText(64, 438, 832, 30, "结论：" + conclusion,
                    theme.scale("bullet", 15), 12, theme.color("text"),
                    TextOp.FontRole.BODY, 1.2, false, theme)) {
                ops.add(op instanceof TextOp t ? t.withAlign(TextOp.Align.CENTER) : op);
            }
        }
        return List.of(new PageContent(ops, slide.getFooter(), slide.getShowPageNo()));
    }

    private String[] columnTitles(String title) {
        if (title != null) {
            String[] parts = title.split("\\s+(?:vs\\.?|VS\\.?|Vs\\.?)\\s+|\\s*与\\s*|\\s*和\\s*");
            if (parts.length == 2 && !parts[0].isBlank() && !parts[1].isBlank()) {
                String rightPart = parts[1].replaceAll("(的区别|的对比|的比较)$", "");
                return new String[]{parts[0].strip(), rightPart.strip()};
            }
        }
        return new String[]{"要点一", "要点二"};
    }
}