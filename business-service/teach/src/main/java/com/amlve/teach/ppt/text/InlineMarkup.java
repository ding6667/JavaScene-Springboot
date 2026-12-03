package com.amlve.teach.ppt.text;

import com.amlve.teach.ppt.model.draw.TextRun;

import java.util.ArrayList;
import java.util.List;

/**
 * 有限行内标记解析：**text** → bold run，`text` → mono run。
 * 未闭合、嵌套或其它 Markdown 一律按纯文本保留，不抛异常。
 * CodeBlock.lines 不经过本类。
 */
public final class InlineMarkup {

    private InlineMarkup() {
    }

    public static List<TextRun> parse(String text) {
        List<TextRun> runs = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            return runs;
        }
        StringBuilder plain = new StringBuilder();
        int i = 0;
        while (i < text.length()) {
            if (text.startsWith("**", i)) {
                int close = text.indexOf("**", i + 2);
                if (close > i + 2) {
                    flushPlain(runs, plain);
                    runs.add(TextRun.bold(text.substring(i + 2, close)));
                    i = close + 2;
                    continue;
                }
            }
            if (text.charAt(i) == '`') {
                int close = text.indexOf('`', i + 1);
                if (close > i + 1) {
                    flushPlain(runs, plain);
                    runs.add(TextRun.mono(text.substring(i + 1, close)));
                    i = close + 1;
                    continue;
                }
            }
            plain.append(text.charAt(i));
            i++;
        }
        flushPlain(runs, plain);
        return runs;
    }

    private static void flushPlain(List<TextRun> runs, StringBuilder plain) {
        if (plain.length() > 0) {
            runs.add(TextRun.plain(plain.toString()));
            plain.setLength(0);
        }
    }
}