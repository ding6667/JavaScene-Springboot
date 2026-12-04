package com.amlve.teach.ppt.model.draw;

/**
 * 一段同格式文本。bold/italic/mono 为 null 时继承所在 TextOp 的基准值；
 * mono=true 表示等宽字体（行内代码），覆盖 fontRole 命中的片段。
 */
public record TextRun(String text, Boolean bold, Boolean italic, String color, Boolean mono) {

    public static TextRun plain(String text) {
        return new TextRun(text, null, null, null, null);
    }

    public static TextRun bold(String text) {
        return new TextRun(text, true, null, null, null);
    }

    public static TextRun mono(String text) {
        return new TextRun(text, null, null, null, true);
    }

    public boolean isBold(boolean base) { return bold != null ? bold : base; }

    public boolean isItalic() { return Boolean.TRUE.equals(italic); }

    public boolean isMono() { return Boolean.TRUE.equals(mono); }

    public String colorOr(String base) { return color != null ? color : base; }
}