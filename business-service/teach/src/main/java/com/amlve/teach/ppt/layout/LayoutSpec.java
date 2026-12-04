package com.amlve.teach.ppt.layout;

/**
 * 画布/边距/页脚全局常量（单位 pt）。布局常量只存在于后端，
 * 预览与导出共用同一份 DrawOp，前端不得复制。
 */
public final class LayoutSpec {

    public static final double CANVAS_W = 960;
    public static final double CANVAS_H = 540;

    public static final double MARGIN_X = 64;
    public static final double CONTENT_W = CANVAS_W - MARGIN_X * 2;

    public static final double TITLE_Y = 44;
    public static final double TITLE_H = 40;
    public static final double TITLE_SIZE = 30;

    public static final double SEP_Y = 92;
    public static final double SEP_H = 2;

    public static final double CONTENT_TOP = 100;
    /** 正文区底边界（页脚上方） */
    public static final double CONTENT_BOTTOM = 476;

    public static final double FOOTER_Y = 500;
    public static final double FOOTER_H = 18;
    public static final double FOOTER_SIZE = 11;
    /** 页码右对齐边界 */
    public static final double PAGE_NO_RIGHT = 896;

    private LayoutSpec() {
    }
}