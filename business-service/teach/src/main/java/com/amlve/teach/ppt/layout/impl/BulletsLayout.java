package com.amlve.teach.ppt.layout.impl;

import com.amlve.teach.ppt.layout.LayoutRenderer;
import com.amlve.teach.ppt.layout.LayoutSupport;
import com.amlve.teach.ppt.layout.PageContent;
import com.amlve.teach.ppt.layout.RenderContext;
import com.amlve.teach.ppt.model.Block;
import com.amlve.teach.ppt.model.LayoutType;
import com.amlve.teach.ppt.model.Slide;
import com.amlve.teach.ppt.model.draw.DrawOp;
import com.amlve.teach.ppt.theme.ThemeToken;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/** 兜底版式：单栏要点，每页最多 5 条，第 6 条起拆页（最多 3 页），第 2 页起标题加「（续）」 */
@Component
@RequiredArgsConstructor
public class BulletsLayout implements LayoutRenderer {

    private static final int PER_PAGE = 5;
    private static final int MAX_PAGES = 3;

    private final LayoutSupport support;

    @Override
    public LayoutType layout() {
        return LayoutType.BULLETS;
    }

    @Override
    public List<PageContent> render(Slide slide, ThemeToken theme, RenderContext ctx) {
        List<Block.BulletItem> items = List.of();
        for (Block block : slide.getBlocks()) {
            if (block instanceof Block.BulletBlock bullets) {
                items = bullets.items();
                break;
            }
        }
        List<PageContent> pages = new ArrayList<>();
        if (items.isEmpty()) {
            pages.add(new PageContent(new ArrayList<>(support.title(slide, theme, true)),
                    slide.getFooter(), slide.getShowPageNo()));
            return pages;
        }
        int total = Math.min(items.size(), PER_PAGE * MAX_PAGES);
        for (int start = 0, page = 1; start < total; start += PER_PAGE, page++) {
            List<Block.BulletItem> chunk = items.subList(start, Math.min(start + PER_PAGE, total));
            String title = page == 1 ? slide.getTitle() : support.continuation(slide.getTitle());
            List<DrawOp> ops = new ArrayList<>(support.title(title, theme, true, theme.color("heading")));
            ops.addAll(support.bullets(chunk, 64, 108, 832, 38,
                    theme.scale("bodySmall", 16), theme, PER_PAGE));
            pages.add(new PageContent(ops, slide.getFooter(), slide.getShowPageNo()));
        }
        return pages;
    }
}