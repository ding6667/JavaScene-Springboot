package com.amlve.teach.ppt.text;

import com.amlve.teach.ppt.model.draw.TextOp;
import com.amlve.teach.ppt.model.draw.TextRun;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 折行：CJK 逐字可断，拉丁单词只在空格/连字符后断，标点避头尾，
 * 超宽单词按字符强制断行；wrap=false 时不折行、超宽截断加 …。
 * 同一输入必得同一结果（无 HashMap 遍历依赖）。
 */
@Component
@RequiredArgsConstructor
public class TextWrapper {

    /** 行首禁止字符 */
    private static final String NO_LINE_START = "，。、；：？！）》】」』%…,.;:?!)]}";
    /** 行尾禁止字符 */
    private static final String NO_LINE_END = "（《【「『([{￥$#";

    private final FontMetricsProvider metrics;

    public record Line(List<TextRun> runs, double width) {}

    private record Atom(String text, Boolean bold, Boolean italic, String color, Boolean mono, double width) {
        boolean sameFormat(Atom other) {
            return java.util.Objects.equals(bold, other.bold)
                    && java.util.Objects.equals(italic, other.italic)
                    && java.util.Objects.equals(color, other.color)
                    && java.util.Objects.equals(mono, other.mono);
        }
    }

    public List<Line> wrap(List<TextRun> runs, double maxWidth, double sizePt,
                           TextOp.FontRole role, boolean baseBold, boolean wrap) {
        List<Atom> atoms = tokenize(runs, sizePt, role, baseBold);
        if (!wrap) {
            return List.of(singleLineTruncated(atoms, maxWidth, sizePt, role, baseBold));
        }
        List<Line> lines = new ArrayList<>();
        List<Atom> current = new ArrayList<>();
        double currentWidth = 0;
        for (Atom atom : atoms) {
            if (current.isEmpty()) {
                if (isWhitespace(atom.text())) {
                    continue;
                }
                if (atom.width() > maxWidth) {
                    // 单词本身超宽：按字符强制断行
                    List<Atom> pieces = splitAtom(atom, maxWidth, sizePt, role, baseBold);
                    for (int i = 0; i < pieces.size() - 1; i++) {
                        lines.add(toLine(List.of(pieces.get(i))));
                    }
                    Atom last = pieces.get(pieces.size() - 1);
                    current.add(last);
                    currentWidth = last.width();
                    continue;
                }
                current.add(atom);
                currentWidth = atom.width();
                continue;
            }
            if (currentWidth + atom.width() <= maxWidth) {
                current.add(atom);
                currentWidth += atom.width();
                continue;
            }
            // 需要换行：避头尾处理（最多回退 1 个字符，避免死循环）
            Atom next = atom;
            if (NO_LINE_START.contains(atom.text()) && current.size() > 1) {
                Atom last = current.remove(current.size() - 1);
                if (last.text().length() == 1) {
                    currentWidth -= last.width();
                    lines.add(toLine(current));
                    current = new ArrayList<>();
                    current.add(last);
                    current.add(next);
                    currentWidth = last.width() + next.width();
                    continue;
                }
                current.add(last);
            }
            if (!current.isEmpty()) {
                Atom last = current.get(current.size() - 1);
                if (NO_LINE_END.contains(last.text()) && current.size() > 1) {
                    current.remove(current.size() - 1);
                    currentWidth -= last.width();
                    lines.add(toLine(current));
                    current = new ArrayList<>();
                    current.add(last);
                    currentWidth = last.width();
                } else {
                    lines.add(toLine(current));
                    current = new ArrayList<>();
                    currentWidth = 0;
                }
            }
            if (isWhitespace(next.text())) {
                continue;
            }
            if (next.width() > maxWidth) {
                List<Atom> pieces = splitAtom(next, maxWidth, sizePt, role, baseBold);
                for (int i = 0; i < pieces.size() - 1; i++) {
                    lines.add(toLine(List.of(pieces.get(i))));
                }
                Atom last = pieces.get(pieces.size() - 1);
                current.add(last);
                currentWidth = last.width();
            } else {
                current.add(next);
                currentWidth = next.width();
            }
        }
        if (!current.isEmpty()) {
            lines.add(toLine(current));
        }
        if (lines.isEmpty()) {
            lines.add(new Line(List.of(TextRun.plain("")), 0));
        }
        return lines;
    }

    /** 不折行：超宽截断加 … */
    private Line singleLineTruncated(List<Atom> atoms, double maxWidth, double sizePt,
                                     TextOp.FontRole role, boolean baseBold) {
        double total = atoms.stream().mapToDouble(Atom::width).sum();
        if (total <= maxWidth) {
            return toLine(atoms);
        }
        double ellipsisWidth = metrics.width("…", sizePt, role, baseBold, false);
        List<Atom> kept = new ArrayList<>();
        double width = 0;
        for (Atom atom : atoms) {
            if (width + atom.width() + ellipsisWidth > maxWidth) {
                break;
            }
            kept.add(atom);
            width += atom.width();
        }
        kept.add(new Atom("…", null, null, null, null, ellipsisWidth));
        return toLine(kept);
    }

    private List<Atom> splitAtom(Atom atom, double maxWidth, double sizePt,
                                 TextOp.FontRole role, boolean baseBold) {
        List<Atom> pieces = new ArrayList<>();
        StringBuilder buffer = new StringBuilder();
        double width = 0;
        for (int i = 0; i < atom.text().length(); i++) {
            char c = atom.text().charAt(i);
            double charWidth = metrics.width(String.valueOf(c), sizePt, role,
                    atom.bold() != null ? atom.bold() : baseBold, Boolean.TRUE.equals(atom.mono()));
            if (width + charWidth > maxWidth && buffer.length() > 0) {
                pieces.add(new Atom(buffer.toString(), atom.bold(), atom.italic(), atom.color(), atom.mono(), width));
                buffer.setLength(0);
                width = 0;
            }
            buffer.append(c);
            width += charWidth;
        }
        if (buffer.length() > 0) {
            pieces.add(new Atom(buffer.toString(), atom.bold(), atom.italic(), atom.color(), atom.mono(), width));
        }
        return pieces;
    }

    /** 切分单位：CJK 字符、全角标点、拉丁单词、空白、其它符号 */
    private List<Atom> tokenize(List<TextRun> runs, double sizePt, TextOp.FontRole role, boolean baseBold) {
        List<Atom> atoms = new ArrayList<>();
        for (TextRun run : runs) {
            String text = run.text();
            if (text == null || text.isEmpty()) {
                continue;
            }
            boolean bold = run.bold() != null ? run.bold() : baseBold;
            boolean mono = run.isMono();
            int i = 0;
            while (i < text.length()) {
                char c = text.charAt(i);
                int start = i;
                if (isWhitespace(c)) {
                    i++;
                } else if (FontMetricsProvider.isWide(c)) {
                    i++;
                } else if (isWordChar(c)) {
                    while (i < text.length() && isWordChar(text.charAt(i))) {
                        i++;
                    }
                } else {
                    i++;
                }
                String piece = text.substring(start, i);
                double width = metrics.width(piece, sizePt, role, bold, mono);
                atoms.add(new Atom(piece, run.bold(), run.italic(), run.color(), run.mono(), width));
            }
        }
        return atoms;
    }

    private static boolean isWordChar(char c) {
        return Character.isLetterOrDigit(c) && !FontMetricsProvider.isWide(c) || c == '-' || c == '_';
    }

    private static boolean isWhitespace(String text) {
        return text.length() == 1 && Character.isWhitespace(text.charAt(0));
    }

    private static boolean isWhitespace(char c) {
        return Character.isWhitespace(c);
    }

    /** 相邻同格式 atom 合并为 run */
    private Line toLine(List<Atom> atoms) {
        List<TextRun> runs = new ArrayList<>();
        StringBuilder buffer = new StringBuilder();
        Atom format = null;
        double width = 0;
        for (Atom atom : atoms) {
            width += atom.width();
            if (format != null && !format.sameFormat(atom)) {
                runs.add(new TextRun(buffer.toString(), format.bold(), format.italic(), format.color(), format.mono()));
                buffer.setLength(0);
            }
            format = atom;
            buffer.append(atom.text());
        }
        if (format != null && buffer.length() > 0) {
            runs.add(new TextRun(buffer.toString(), format.bold(), format.italic(), format.color(), format.mono()));
        }
        return new Line(runs, width);
    }
}