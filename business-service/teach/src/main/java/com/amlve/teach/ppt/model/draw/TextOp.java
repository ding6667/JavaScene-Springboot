package com.amlve.teach.ppt.model.draw;

import java.util.List;

/**
 * 文本指令。fontRole 是整段默认字体角色（HEADING/BODY/MONO → theme.fonts.*），
 * runs[].mono 只覆盖命中的 run。align/valign 序列化统一大写。
 */
public record TextOp(double x, double y, double w, double h,
                     List<TextRun> runs, double size, String color, boolean bold,
                     Align align, VAlign valign, FontRole fontRole,
                     double lineHeight, boolean wrap) implements DrawOp {

    public enum Align { LEFT, CENTER, RIGHT }

    public enum VAlign { TOP, MIDDLE, BOTTOM }

    public enum FontRole { BODY, HEADING, MONO }

    @Override public String type() { return "text"; }

    public static TextOp of(double x, double y, double w, double h,
                            List<TextRun> runs, double size, String color) {
        return new TextOp(x, y, w, h, runs, size, color, false,
                Align.LEFT, VAlign.TOP, FontRole.BODY, 1.25, true);
    }

    public static TextOp single(double x, double y, double w, double h,
                                String text, double size, String color) {
        return of(x, y, w, h, List.of(TextRun.plain(text)), size, color);
    }

    public TextOp withBold(boolean value) {
        return new TextOp(x, y, w, h, runs, size, color, value, align, valign, fontRole, lineHeight, wrap);
    }

    public TextOp withAlign(Align value) {
        return new TextOp(x, y, w, h, runs, size, color, bold, value, valign, fontRole, lineHeight, wrap);
    }

    public TextOp withValign(VAlign value) {
        return new TextOp(x, y, w, h, runs, size, color, bold, align, value, fontRole, lineHeight, wrap);
    }

    public TextOp withFontRole(FontRole value) {
        return new TextOp(x, y, w, h, runs, size, color, bold, align, valign, value, lineHeight, wrap);
    }

    public TextOp withLineHeight(double value) {
        return new TextOp(x, y, w, h, runs, size, color, bold, align, valign, fontRole, value, wrap);
    }

    public TextOp withWrap(boolean value) {
        return new TextOp(x, y, w, h, runs, size, color, bold, align, valign, fontRole, lineHeight, value);
    }

    public TextOp withSize(double value) {
        return new TextOp(x, y, w, h, runs, value, color, bold, align, valign, fontRole, lineHeight, wrap);
    }

    public TextOp withRuns(List<TextRun> value) {
        return new TextOp(x, y, w, h, value, size, color, bold, align, valign, fontRole, lineHeight, wrap);
    }
}