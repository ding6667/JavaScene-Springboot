package com.amlve.teach.ppt.layout;

import com.amlve.teach.ppt.model.Block;
import com.amlve.teach.ppt.model.Slide;
import com.amlve.teach.ppt.model.draw.DrawOp;
import com.amlve.teach.ppt.model.draw.RectOp;
import com.amlve.teach.ppt.model.draw.TextOp;
import com.amlve.teach.ppt.model.draw.TextRun;
import com.amlve.teach.ppt.text.FitEngine;
import com.amlve.teach.ppt.text.InlineMarkup;
import com.amlve.teach.ppt.text.TextWrapper;
import com.amlve.teach.ppt.theme.ThemeToken;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 版式渲染共享助手：标题/要点/代码框/表格/适配文本的 DrawOp 产出。
 * 所有槽位几何来自设计文档 5.3，只此一份实现。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LayoutSupport {

    private final FitEngine fit;

    /** 标题 + 标题下分隔线（COVER 无分隔线） */
    public List<DrawOp> title(Slide slide, ThemeToken theme, boolean separator) {
        return title(slide.getTitle(), theme, separator, theme.color("heading"));
    }

    public List<DrawOp> title(String text, ThemeToken theme, boolean separator, String color) {
        List<DrawOp> ops = new ArrayList<>(fitText(LayoutSpec.MARGIN_X, LayoutSpec.TITLE_Y,
                LayoutSpec.CONTENT_W, LayoutSpec.TITLE_H, text,
                theme.scale("title", LayoutSpec.TITLE_SIZE), 22,
                color, TextOp.FontRole.HEADING, 1.1, true, theme));
        if (separator) {
            ops.add(RectOp.of(LayoutSpec.MARGIN_X, LayoutSpec.SEP_Y, LayoutSpec.CONTENT_W,
                    LayoutSpec.SEP_H, theme.color("border")));
        }
        return ops;
    }

    /**
     * 适配文本：三档降级后仍装不下（不可拆槽位）时按档 2 语义强行截断，宁可少显示也不溢出。
     */
    public List<DrawOp> fitText(double x, double y, double w, double h, String text,
                                double basePt, double minPt, String color, TextOp.FontRole role,
                                double lineHeight, boolean bold, ThemeToken theme) {
        return fitText(x, y, w, h, List.of(FitEngine.Paragraph.of(text)), basePt, minPt,
                color, role, lineHeight, bold, theme);
    }

    public List<DrawOp> fitText(double x, double y, double w, double h, List<FitEngine.Paragraph> paragraphs,
                                double basePt, double minPt, String color, TextOp.FontRole role,
                                double lineHeight, boolean bold, ThemeToken theme) {
        if (paragraphs.isEmpty()) {
            return List.of();
        }
        FitEngine.Slot slot = new FitEngine.Slot(x, y, w, h, 0, basePt, minPt, role);
        double widthSafety = fit.widthSafety(theme);
        FitEngine.FitResult result = fit.fit(slot, paragraphs, lineHeight, bold, widthSafety);
        double size = result.sizePt();
        List<TextWrapper.Line> lines;
        if (result.needsSplit()) {
            FitEngine.LayoutResult laid = fit.layout(slot, paragraphs, basePt, lineHeight, bold, widthSafety);
            size = basePt;
            lines = clipLines(laid.lines(), h, basePt, lineHeight);
            log.warn("槽位 ({},{},{},{}) 内容超限且不可拆页，强行截断", x, y, w, h);
        } else {
            lines = result.layout().lines();
        }
        return List.of(textOp(x, y, w, h, lines, size, color, role, lineHeight, bold));
    }

    /** 要点列表：每条固定行高预算，marker + 文本；超预算单条内部截断 */
    public List<DrawOp> bullets(List<Block.BulletItem> items, double x, double y, double w,
                                double perItem, double size, ThemeToken theme, int maxItems) {
        List<DrawOp> ops = new ArrayList<>();
        int count = Math.min(items.size(), maxItems);
        for (int i = 0; i < count; i++) {
            Block.BulletItem item = items.get(i);
            double itemY = y + i * perItem;
            double indent = item.level() == 2 ? 20 : 0;
            double textX = x + 20 + indent;
            double textW = w - 20 - indent;
            double textH = perItem - 6;
            ops.add(TextOp.single(x + indent, itemY + 2, 16, size * 1.3, "•",
                    size * 0.9, theme.color("accent")).withFontRole(TextOp.FontRole.BODY));
            ops.addAll(fitText(textX, itemY, textW, textH, item.text(), size, Math.max(size - 4, 9),
                    theme.color("text"), TextOp.FontRole.BODY, 1.3, false, theme));
        }
        return ops;
    }

    /**
     * 代码框：圆角底 + 等宽文本，不折行（超宽截断加 …），行距 linePt。
     * 超出框高的行直接裁掉（拆页由 CODE 版式负责）。
     */
    public List<DrawOp> codeBox(double x, double y, double w, double h, List<String> lines,
                                double sizePt, double linePt, ThemeToken theme) {
        List<DrawOp> ops = new ArrayList<>();
        ops.add(RectOp.rounded(x, y, w, h, theme.color("codeBg"), 6));
        double inset = 12;
        int maxLines = Math.max(1, (int) Math.floor((h - inset * 2 + (linePt - sizePt * 1.25)) / linePt));
        List<String> visible = lines.size() > maxLines ? lines.subList(0, maxLines) : lines;
        List<TextRun> runs = new ArrayList<>();
        for (int i = 0; i < visible.size(); i++) {
            String text = visible.get(i);
            runs.add(new TextRun(i < visible.size() - 1 ? text + "\n" : text, null, null, null, true));
        }
        double lineHeight = linePt / sizePt;
        ops.add(new TextOp(x + inset, y + inset, w - inset * 2, h - inset * 2, runs,
                sizePt, theme.color("codeText"), false, TextOp.Align.LEFT, TextOp.VAlign.TOP,
                TextOp.FontRole.MONO, lineHeight, false));
        return ops;
    }

    /** 表格拆成 rect + text（前端无需表格逻辑）；行高由调用方按可用高度收敛 */
    public List<DrawOp> table(double x, double y, double w, List<String> headers, List<List<String>> rows,
                              double headerH, double rowH, ThemeToken theme) {
        List<DrawOp> ops = new ArrayList<>();
        int cols = headers.size();
        double colW = w / cols;
        double cellSize = 14;
        // 表头
        ops.add(RectOp.of(x, y, w, headerH, theme.color("tableHeaderBg")));
        for (int c = 0; c < cols; c++) {
            ops.addAll(fitText(x + c * colW + 8, y + 4, colW - 16, headerH - 8, headers.get(c),
                    cellSize, 10, theme.color("tableHeaderText"), TextOp.FontRole.BODY, 1.15, true, theme));
        }
        // 数据行
        for (int r = 0; r < rows.size(); r++) {
            double rowY = y + headerH + r * rowH;
            List<String> row = rows.get(r);
            String fill = r % 2 == 0 ? theme.color("surface") : null;
            ops.add(RectOp.stroked(x, rowY, w, rowH, fill, theme.color("border"), 1));
            for (int c = 0; c < cols; c++) {
                String cell = c < row.size() ? row.get(c) : "";
                if (c > 0) {
                    ops.add(RectOp.of(x + c * colW, rowY, 1, rowH, theme.color("border")));
                }
                ops.addAll(fitText(x + c * colW + 8, rowY + 4, colW - 16, rowH - 8, cell,
                        cellSize, 10, theme.color("text"), TextOp.FontRole.BODY, 1.15, false, theme));
            }
        }
        return ops;
    }

    /** 折行结果 → 单个 TextOp（行间以 \n 连接，渲染端按段落拆分） */
    public TextOp textOp(double x, double y, double w, double h, List<TextWrapper.Line> lines,
                         double size, String color, TextOp.FontRole role, double lineHeight, boolean bold) {
        return new TextOp(x, y, w, h, runsOfLines(lines), size, color, bold,
                TextOp.Align.LEFT, TextOp.VAlign.TOP, role, lineHeight, true);
    }

    public List<TextRun> runsOfLines(List<TextWrapper.Line> lines) {
        List<TextRun> runs = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            List<TextRun> lineRuns = lines.get(i).runs();
            for (int j = 0; j < lineRuns.size(); j++) {
                TextRun run = lineRuns.get(j);
                boolean lastOfLine = j == lineRuns.size() - 1;
                String text = lastOfLine && i < lines.size() - 1 ? run.text() + "\n" : run.text();
                runs.add(new TextRun(text, run.bold(), run.italic(), run.color(), run.mono()));
            }
        }
        return runs;
    }

    /** 按高度预算裁剪行数（强行截断用） */
    public List<TextWrapper.Line> clipLines(List<TextWrapper.Line> lines, double h,
                                            double sizePt, double lineHeight) {
        int maxLines = Math.max(1, (int) Math.floor(h * fit.safetyFactor() / (sizePt * lineHeight)));
        return lines.size() > maxLines ? lines.subList(0, maxLines) : lines;
    }

    public String continuation(String title) {
        return title + "（续）";
    }

    /** 行内标记解析快捷入口 */
    public List<TextRun> runs(String text) {
        return InlineMarkup.parse(text);
    }
}