package com.amlve.teach.ppt.model.draw;

/**
 * 图片指令。src 为逻辑引用（asset:{assetId}@{variant}，origin 可省略），
 * DrawOp 中不出现任何绝对路径；opacity 缺省 1.0（序列化时 1 省略不写）。
 * 背景图的 fit 已由 PageDecorator 折算成最终矩形，渲染端不再做裁剪分支。
 */
public record ImageOp(double x, double y, double w, double h, String src, double opacity) implements DrawOp {

    @Override public String type() { return "image"; }

    public ImageOp(double x, double y, double w, double h, String src) {
        this(x, y, w, h, src, 1.0);
    }
}