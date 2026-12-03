package com.amlve.teach.ppt.model;

import java.util.List;

/**
 * 内容块密封接口。Image/Formula 为占位实现：可解析存入 IR，
 * 渲染层按兼容矩阵统一处置（image 忽略、formula 转文本）。
 */
public sealed interface Block {

    String type();

    record TextBlock(String text) implements Block {
        @Override public String type() { return "text"; }
    }

    record BulletItem(String text, int weight, int level) {
        public BulletItem(String text) { this(text, 5, 1); }
    }

    record BulletBlock(List<BulletItem> items) implements Block {
        @Override public String type() { return "bullets"; }
    }

    record CodeBlock(String lang, List<String> lines, String caption) implements Block {
        @Override public String type() { return "code"; }
    }

    record TableBlock(List<String> headers, List<List<String>> rows) implements Block {
        @Override public String type() { return "table"; }
    }

    record QuoteBlock(String text, String cite) implements Block {
        @Override public String type() { return "quote"; }
    }

    record ImageBlock(String src, String alt, String caption) implements Block {
        @Override public String type() { return "image"; }
    }

    record FormulaBlock(String latex, String fallbackText) implements Block {
        @Override public String type() { return "formula"; }
    }
}