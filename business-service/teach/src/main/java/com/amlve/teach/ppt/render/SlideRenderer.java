package com.amlve.teach.ppt.render;

import com.amlve.teach.ppt.RenderResult;
import com.amlve.teach.ppt.model.SlideDeck;
import com.amlve.teach.ppt.theme.ThemeToken;

/** IR → pptx 渲染器接口。渲染器必须位于本接口之后（PR-1：IR 是资产，渲染器是实现） */
public interface SlideRenderer {

    RenderResult render(SlideDeck deck, ThemeToken theme);
}