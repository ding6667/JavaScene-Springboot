package com.amlve.teach.ppt.model.draw;

/**
 * 矩形指令，也用于表格单元格与分隔线（h<=2）。单位 pt。
 * fill/stroke 为 #RRGGBB 或 null；gradient 非空时 fill 为渐变起点色。
 */
public record RectOp(double x, double y, double w, double h,
                     String fill, String stroke, double strokeWidth, double radius,
                     Gradient gradient) implements DrawOp {

    /** 两停靠点线性渐变；(x1,y1)→(x2,y2) 为渐变向量（pt，相对画布） */
    public record Gradient(double x1, double y1, double x2, double y2, String fillTo) {}

    @Override public String type() { return "rect"; }

    public static RectOp of(double x, double y, double w, double h, String fill) {
        return new RectOp(x, y, w, h, fill, null, 0, 0, null);
    }

    public static RectOp rounded(double x, double y, double w, double h, String fill, double radius) {
        return new RectOp(x, y, w, h, fill, null, 0, radius, null);
    }

    public static RectOp stroked(double x, double y, double w, double h, String fill,
                                 String stroke, double strokeWidth) {
        return new RectOp(x, y, w, h, fill, stroke, strokeWidth, 0, null);
    }

    public static RectOp gradient(double x, double y, double w, double h, String fill, Gradient g) {
        return new RectOp(x, y, w, h, fill, null, 0, 0, g);
    }
}