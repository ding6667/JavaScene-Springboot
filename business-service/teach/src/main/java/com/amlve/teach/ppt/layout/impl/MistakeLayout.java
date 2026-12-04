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
import com.amlve.teach.ppt.model.draw.TextRun;
import com.amlve.teach.ppt.theme.ThemeToken;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 易错点：错误块 / 正确块 / 原因条。
 * 不用 emoji 图标，左侧色条 + 文字标签，避免字体缺字。
 */
@Component
@RequiredArgsConstructor
public class MistakeLayout implements LayoutRenderer {

    private final LayoutSupport support;

    @Override
    public LayoutType layout() {
        return LayoutType.MISTAKE;
    }

    @Override
    public List<PageContent> render(Slide slide, ThemeToken theme, RenderContext ctx) {
        List<Block> contents = new ArrayList<>();
        String cause = null;
        for (Block block : slide.getBlocks()) {
            switch (block) {
                case Block.CodeBlock b -> contents.add(b);
                case Block.TextBlock b -> {
                    if (contents.size() < 2) {
                        contents.add(b);
                    } else {
                        cause = cause == null ? b.text() : cause + "；" + b.text();
                    }
                }
                default -> { }
            }
        }
        List<DrawOp> ops = new ArrayList<>(support.title(slide.getTitle(), theme, false, theme.color("danger")));
        if (!contents.isEmpty()) {
            block(ops, contents.get(0), 96, theme.color("danger"), "错误写法", theme);
        }
        if (contents.size() > 1) {
            block(ops, contents.get(1), 274, theme.color("success"), "正确写法", theme);
        }
        if (cause != null) {
            ops.addAll(support.fitText(64, 456, 832, 30, "原因：" + cause,
                    14, 11, theme.color("text"), TextOp.FontRole.BODY, 1.2, false, theme));
        }
        return List.of(new PageContent(ops, slide.getFooter(), slide.getShowPageNo()));
    }

    private void block(List<DrawOp> ops, Block content, double y, String accent, String label, ThemeToken theme) {
        ops.add(RectOp.of(64, y, 832, 168, theme.color("surface")));
        ops.add(RectOp.of(64, y, 4, 168, accent));
        ops.add(TextOp.single(84, y + 8, 792, 24, label, 13, accent).withBold(true));
        double contentY = y + 36;
        if (content instanceof Block.CodeBlock code) {
            List<String> lines = code.lines();
            int maxLines = 6;
            List<String> visible = lines.size() > maxLines ? lines.subList(0, maxLines) : lines;
            List<TextRun> runs = new ArrayList<>();
            for (int i = 0; i < visible.size(); i++) {
                runs.add(new TextRun(i < visible.size() - 1 ? visible.get(i) + "\n" : visible.get(i),
                        null, null, null, true));
            }
            ops.add(new TextOp(84, contentY, 792, 124, runs, theme.scale("code", 13),
                    theme.color("text"), false, TextOp.Align.LEFT, TextOp.VAlign.TOP,
                    TextOp.FontRole.MONO, 20.0 / 13, false));
        } else if (content instanceof Block.TextBlock text) {
            ops.addAll(support.fitText(84, contentY, 792, 124, text.text(),
                    theme.scale("bullet", 15), 12, theme.color("text"),
                    TextOp.FontRole.BODY, 1.35, false, theme));
        }
    }
}