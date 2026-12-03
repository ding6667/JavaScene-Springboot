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

/** 语法/规则：语法格式条 + 要点 + 最小示例（首个 Code 进语法条、第二个进示例） */
@Component
@RequiredArgsConstructor
public class RuleLayout implements LayoutRenderer {

    private final LayoutSupport support;

    @Override
    public LayoutType layout() {
        return LayoutType.RULE;
    }

    @Override
    public List<PageContent> render(Slide slide, ThemeToken theme, RenderContext ctx) {
        List<String> syntax = null;
        List<String> example = null;
        List<Block.BulletItem> items = List.of();
        for (Block block : slide.getBlocks()) {
            switch (block) {
                case Block.CodeBlock b -> {
                    if (syntax == null) {
                        syntax = b.lines();
                    } else if (example == null) {
                        example = b.lines();
                    }
                }
                case Block.BulletBlock b -> items = b.items();
                default -> { }
            }
        }
        List<DrawOp> ops = new ArrayList<>(support.title(slide, theme, true));
        if (syntax != null) {
            ops.addAll(support.codeBox(64, 106, 832, 44, syntax, 16, 20, theme));
        }
        ops.addAll(support.bullets(items, 64, 166, 832, 32,
                theme.scale("bullet", 15), theme, 5));
        if (example != null) {
            ops.addAll(support.codeBox(64, 356, 832, 118, example,
                    theme.scale("code", 13), 15.5, theme));
        }
        return List.of(new PageContent(ops, slide.getFooter(), slide.getShowPageNo()));
    }
}