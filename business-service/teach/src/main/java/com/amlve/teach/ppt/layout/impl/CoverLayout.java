package com.amlve.teach.ppt.layout.impl;

import com.amlve.teach.ppt.layout.LayoutRenderer;
import com.amlve.teach.ppt.layout.LayoutSupport;
import com.amlve.teach.ppt.layout.PageContent;
import com.amlve.teach.ppt.layout.RenderContext;
import com.amlve.teach.ppt.model.LayoutType;
import com.amlve.teach.ppt.model.Slide;
import com.amlve.teach.ppt.model.draw.DrawOp;
import com.amlve.teach.ppt.model.draw.RectOp;
import com.amlve.teach.ppt.model.draw.TextOp;
import com.amlve.teach.ppt.theme.ThemeToken;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/** 封面：装饰竖条 + 主标题 + 副标题 + 元信息；不显示页码 */
@Component
@RequiredArgsConstructor
public class CoverLayout implements LayoutRenderer {

    private final LayoutSupport support;

    @Override
    public LayoutType layout() {
        return LayoutType.COVER;
    }

    @Override
    public List<PageContent> render(Slide slide, ThemeToken theme, RenderContext ctx) {
        List<DrawOp> ops = new ArrayList<>();
        ops.add(RectOp.of(80, 150, 56, 6, theme.color("accent")));
        for (DrawOp op : support.fitText(80, 178, 800, 76, slide.getTitle(),
                theme.scale("coverTitle", 40), 28, theme.color("heading"),
                TextOp.FontRole.HEADING, 1.15, true, theme)) {
            ops.add(op instanceof TextOp text ? text.withValign(TextOp.VAlign.MIDDLE) : op);
        }
        if (StringUtils.hasText(slide.getSubtitle())) {
            ops.addAll(support.fitText(80, 264, 800, 34, slide.getSubtitle(),
                    theme.scale("subtitle", 20), 14, theme.color("textMuted"),
                    TextOp.FontRole.BODY, 1.2, false, theme));
        }
        if (StringUtils.hasText(slide.getFooter())) {
            ops.add(TextOp.single(80, 420, 800, 24, slide.getFooter(),
                    theme.scale("caption", 12), theme.color("textMuted")));
        }
        return List.of(new PageContent(ops, null, false));
    }
}