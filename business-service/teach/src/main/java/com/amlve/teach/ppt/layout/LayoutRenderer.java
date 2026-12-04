package com.amlve.teach.ppt.layout;

import com.amlve.teach.ppt.model.LayoutType;
import com.amlve.teach.ppt.model.Slide;
import com.amlve.teach.ppt.theme.ThemeToken;

import java.util.List;

/**
 * 版式渲染 SPI。只产出内容槽位，允许返回多页（fit 拆页时，第 2 页起标题加「（续）」）。
 * 不绘制背景、页脚、页码。入参 Slide 的 blocks 已由 BlockNormalizer 归一化。
 */
public interface LayoutRenderer {

    LayoutType layout();

    List<PageContent> render(Slide slide, ThemeToken theme, RenderContext ctx);
}