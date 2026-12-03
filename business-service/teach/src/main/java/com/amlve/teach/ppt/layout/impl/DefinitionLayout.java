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
 * 概念定义：定义正文 + 类比卡片 + 要点。
 * 要点超过 5 条时拆页：页 1 定义+类比，页 2 起要点（标题加「（续）」）。
 */
@Component
@RequiredArgsConstructor
public class DefinitionLayout implements LayoutRenderer {

    private final LayoutSupport support;

    @Override
    public LayoutType layout() {
        return LayoutType.DEFINITION;
    }

    @Override
    public List<PageContent> render(Slide slide, ThemeToken theme, RenderContext ctx) {
        String definition = null;
        Block.QuoteBlock analogy = null;
        List<Block.BulletItem> items = List.of();
        for (Block block : slide.getBlocks()) {
            switch (block) {
                case Block.TextBlock b -> definition = b.text();
                case Block.QuoteBlock b -> analogy = b;
                case Block.BulletBlock b -> items = b.items();
                default -> { }
            }
        }

        List<DrawOp> head = new ArrayList<>(support.title(slide, theme, true));
        if (definition != null) {
            head.addAll(support.fitText(64, 110, 832, 80, definition,
                    theme.scale("body", 18), 14, theme.color("text"),
                    TextOp.FontRole.BODY, 1.5, false, theme));
        }
        if (analogy != null) {
            head.add(RectOp.of(64, 200, 832, 56, theme.color("surface")));
            head.add(RectOp.of(64, 200, 5, 56, theme.color("accent")));
            String text = analogy.cite() != null && !analogy.cite().isBlank()
                    ? analogy.text() + " —— " + analogy.cite() : analogy.text();
            for (DrawOp op : support.fitText(84, 208, 796, 40, text,
                    theme.scale("bullet", 15), 12, theme.color("text"),
                    TextOp.FontRole.BODY, 1.25, false, theme)) {
                head.add(op instanceof TextOp t ? t.withValign(TextOp.VAlign.MIDDLE) : op);
            }
        }

        List<PageContent> pages = new ArrayList<>();
        if (items.size() <= 5) {
            List<DrawOp> ops = new ArrayList<>(head);
            ops.addAll(support.bullets(items, 64, 276, 832, 34,
                    theme.scale("bullet", 15), theme, 5));
            pages.add(new PageContent(ops, slide.getFooter(), slide.getShowPageNo()));
            return pages;
        }
        // 拆页：页 1 定义+类比；要点每页 5 条，最多 3 页
        pages.add(new PageContent(head, slide.getFooter(), slide.getShowPageNo()));
        int maxPages = 3;
        for (int start = 0, page = 2; start < items.size() && page <= maxPages; start += 5, page++) {
            List<Block.BulletItem> chunk = items.subList(start, Math.min(start + 5, items.size()));
            List<DrawOp> ops = new ArrayList<>(support.title(support.continuation(slide.getTitle()),
                    theme, true, theme.color("heading")));
            ops.addAll(support.bullets(chunk, 64, 108, 832, 38,
                    theme.scale("bodySmall", 16), theme, 5));
            pages.add(new PageContent(ops, slide.getFooter(), slide.getShowPageNo()));
        }
        return pages;
    }
}