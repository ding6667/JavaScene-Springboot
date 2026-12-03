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

import java.util.ArrayList;
import java.util.List;

/** 随堂练习：2~3 题，每题块高 116；题干 + 选项两列排布 */
@Component
@RequiredArgsConstructor
public class QuizLayout implements LayoutRenderer {

    private final LayoutSupport support;

    @Override
    public LayoutType layout() {
        return LayoutType.QUIZ;
    }

    @Override
    public List<PageContent> render(Slide slide, ThemeToken theme, RenderContext ctx) {
        List<DrawOp> ops = new ArrayList<>(support.title(slide, theme, true));
        String stem = null;
        int questionIndex = 0;
        for (Block block : slide.getBlocks()) {
            if (questionIndex >= 3) {
                break;
            }
            switch (block) {
                case Block.TextBlock b -> {
                    if (stem != null) {
                        question(ops, stem, List.of(), questionIndex++, theme);
                    }
                    stem = b.text();
                }
                case Block.BulletBlock b -> {
                    question(ops, stem, b.items(), questionIndex++, theme);
                    stem = null;
                }
                default -> { }
            }
        }
        if (stem != null && questionIndex < 3) {
            question(ops, stem, List.of(), questionIndex, theme);
        }
        return List.of(new PageContent(ops, slide.getFooter(), slide.getShowPageNo()));
    }

    private void question(List<DrawOp> ops, String stem, List<Block.BulletItem> options,
                          int index, ThemeToken theme) {
        double y = 106 + index * 116;
        String stemText = (index + 1) + ". " + (stem == null ? "" : stem);
        ops.addAll(support.fitText(64, y, 832, 30, stemText,
                theme.scale("bodySmall", 16), 12, theme.color("text"),
                TextOp.FontRole.BODY, 1.2, true, theme));
        int count = Math.min(options.size(), 4);
        for (int i = 0; i < count; i++) {
            double colX = i % 2 == 0 ? 80 : 496;
            double rowY = y + 34 + (i / 2) * 38;
            String label = String.valueOf((char) ('A' + i));
            ops.addAll(support.fitText(colX, rowY, 396, 34, label + ". " + options.get(i).text(),
                    14, 11, theme.color("textMuted"), TextOp.FontRole.BODY, 1.2, false, theme));
        }
    }
}