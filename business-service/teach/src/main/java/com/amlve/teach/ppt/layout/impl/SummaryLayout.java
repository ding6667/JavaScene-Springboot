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
 * 总结：回顾要点 + 金句条 + 下节预告。
 * showPageNo 未显式给出时保持 null：作为末页时由组装层默认不显示页码。
 */
@Component
@RequiredArgsConstructor
public class SummaryLayout implements LayoutRenderer {

    private final LayoutSupport support;

    @Override
    public LayoutType layout() {
        return LayoutType.SUMMARY;
    }

    @Override
    public List<PageContent> render(Slide slide, ThemeToken theme, RenderContext ctx) {
        List<Block.BulletItem> items = List.of();
        String motto = null;
        String next = null;
        for (Block block : slide.getBlocks()) {
            switch (block) {
                case Block.BulletBlock b -> items = b.items();
                case Block.QuoteBlock b -> motto = b.text();
                case Block.TextBlock b -> next = b.text();
                default -> { }
            }
        }
        List<DrawOp> ops = new ArrayList<>(support.title(slide, theme, true));
        ops.addAll(support.bullets(items, 64, 108, 832, 40,
                theme.scale("bodySmall", 16), theme, 4));
        if (motto != null) {
            ops.add(RectOp.rounded(96, 306, 768, 56, theme.color("accentSoft"), 8));
            for (DrawOp op : support.fitText(112, 314, 736, 40, motto,
                    theme.scale("subtitle", 20), 14, theme.color("accent"),
                    TextOp.FontRole.HEADING, 1.2, true, theme)) {
                ops.add(op instanceof TextOp t
                        ? t.withAlign(TextOp.Align.CENTER).withValign(TextOp.VAlign.MIDDLE) : op);
            }
        }
        if (next != null) {
            ops.addAll(support.fitText(64, 392, 832, 30, "下节课：" + next,
                    14, 11, theme.color("textMuted"), TextOp.FontRole.BODY, 1.2, false, theme));
        }
        return List.of(new PageContent(ops, slide.getFooter(), slide.getShowPageNo()));
    }
}