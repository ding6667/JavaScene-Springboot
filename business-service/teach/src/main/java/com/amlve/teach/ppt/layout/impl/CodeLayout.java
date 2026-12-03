package com.amlve.teach.ppt.layout.impl;

import com.amlve.teach.ppt.layout.LayoutRenderer;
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
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * 代码演示：说明 + 代码框 + 逐行讲解。
 * 代码框高 = min(可用高度, 行数×20+28)；有讲解先扣除 16+30×条数。
 * 装不下的行拆页（页 2 剩余代码+讲解，标题加「（续）」，单页最多拆 3 页）。
 */
@Component
@RequiredArgsConstructor
public class CodeLayout implements LayoutRenderer {

    private static final double CODE_TOP = 130;
    private static final double AVAILABLE = 476 - CODE_TOP;
    private static final double LINE_PT = 20;
    private static final double BOX_PAD = 28;

    private final LayoutSupport support;

    @Override
    public LayoutType layout() {
        return LayoutType.CODE;
    }

    @Override
    public List<PageContent> render(Slide slide, ThemeToken theme, RenderContext ctx) {
        String description = slide.getSubtitle();
        List<String> lines = List.of();
        List<Block.BulletItem> explains = List.of();
        for (Block block : slide.getBlocks()) {
            switch (block) {
                case Block.TextBlock b -> {
                    if (!StringUtils.hasText(description)) {
                        description = b.text();
                    }
                }
                case Block.CodeBlock b -> lines = b.lines();
                case Block.BulletBlock b -> explains = b.items();
                default -> { }
            }
        }
        int explainCount = Math.min(explains.size(), 4);
        double reserved = explainCount > 0 ? 16 + 30.0 * explainCount : 0;

        List<PageContent> pages = new ArrayList<>();
        List<String> remaining = new ArrayList<>(lines);
        String title = slide.getTitle();
        int pageNo = 1;
        while (pageNo <= 3) {
            boolean first = pageNo == 1;
            double top = first ? CODE_TOP : 100;
            double available = 476 - top;
            // 讲解只放在最后一页
            boolean lastChunk;
            double boxBudget = available - reserved;
            int capacity = Math.max(1, (int) Math.floor((boxBudget - BOX_PAD) / LINE_PT));
            lastChunk = remaining.size() <= capacity || pageNo == 3;
            List<String> chunk = remaining.subList(0, Math.min(lastChunk ? remaining.size() : capacity, remaining.size()));
            double boxH = chunk.isEmpty() ? 0
                    : Math.min(chunk.size() * LINE_PT + BOX_PAD, available - (lastChunk ? reserved : 0));

            List<DrawOp> ops = new ArrayList<>(support.title(title, theme, false, theme.color("heading")));
            if (first && StringUtils.hasText(description)) {
                ops.addAll(support.fitText(64, 96, 832, 26, description,
                        theme.scale("bullet", 15), 12, theme.color("textMuted"),
                        TextOp.FontRole.BODY, 1.2, false, theme));
            }
            if (!chunk.isEmpty()) {
                ops.addAll(support.codeBox(64, top, 832, boxH, chunk,
                        theme.scale("code", 13), LINE_PT, theme));
            }
            if (lastChunk && explainCount > 0) {
                double explainY = top + boxH + 16;
                ops.addAll(support.bullets(explains.subList(0, explainCount), 64, explainY, 832, 30,
                        14, theme, 4));
            }
            pages.add(new PageContent(ops, slide.getFooter(), slide.getShowPageNo()));
            remaining = new ArrayList<>(remaining.subList(chunk.size(), remaining.size()));
            if (remaining.isEmpty()) {
                break;
            }
            title = support.continuation(slide.getTitle());
            pageNo++;
        }
        return pages;
    }
}