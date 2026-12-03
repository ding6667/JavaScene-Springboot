package com.amlve.teach.ppt.layout.impl;

import com.amlve.teach.ppt.layout.LayoutRenderer;
import com.amlve.teach.ppt.layout.LayoutSpec;
import com.amlve.teach.ppt.layout.LayoutSupport;
import com.amlve.teach.ppt.layout.PageContent;
import com.amlve.teach.ppt.layout.RenderContext;
import com.amlve.teach.ppt.model.Block;
import com.amlve.teach.ppt.model.LayoutType;
import com.amlve.teach.ppt.model.Slide;
import com.amlve.teach.ppt.model.draw.DrawOp;
import com.amlve.teach.ppt.model.draw.TextOp;
import com.amlve.teach.ppt.theme.ThemeToken;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/** 目录：3~6 条编号列表，每条高 46 */
@Component
@RequiredArgsConstructor
public class AgendaLayout implements LayoutRenderer {

    private final LayoutSupport support;

    @Override
    public LayoutType layout() {
        return LayoutType.AGENDA;
    }

    @Override
    public List<PageContent> render(Slide slide, ThemeToken theme, RenderContext ctx) {
        List<DrawOp> ops = new ArrayList<>(support.title(slide, theme, true));
        List<Block.BulletItem> items = firstItems(slide);
        int count = Math.min(items.size(), 6);
        for (int i = 0; i < count; i++) {
            double itemY = 120 + i * 46;
            ops.add(TextOp.single(96, itemY + 8, 28, 28, String.format("%02d", i + 1),
                    18, theme.color("accent")).withBold(true));
            ops.addAll(support.fitText(136, itemY + 6, 720, 32, items.get(i).text(),
                    theme.scale("subtitle", 20), 14, theme.color("text"),
                    TextOp.FontRole.BODY, 1.2, false, theme));
        }
        return List.of(new PageContent(ops, slide.getFooter(), slide.getShowPageNo()));
    }

    private List<Block.BulletItem> firstItems(Slide slide) {
        for (Block block : slide.getBlocks()) {
            if (block instanceof Block.BulletBlock bullets) {
                return bullets.items();
            }
        }
        return List.of();
    }
}