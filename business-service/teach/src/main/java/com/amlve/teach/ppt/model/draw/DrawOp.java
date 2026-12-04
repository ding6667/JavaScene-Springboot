package com.amlve.teach.ppt.model.draw;

/**
 * 绘制指令密封接口。版式渲染的最终产物，后端 POI 执行成 pptx、前端 DOM/CSS 执行成预览，
 * 两者共用同一份序列。只允许原始数值与 #RRGGBB 字符串，禁止绝对路径/字体对象/颜色对象。
 */
public sealed interface DrawOp permits RectOp, TextOp, ImageOp {

    String type();
}