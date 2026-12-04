package com.amlve.teach.ppt.text;

import com.amlve.teach.config.TeachPptProperties;
import com.amlve.teach.ppt.model.draw.TextOp;
import com.amlve.teach.ppt.model.draw.TextRun;
import com.amlve.teach.ppt.theme.ThemeToken;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 内容适配三档降级：降字号（最多 minShrink 次，每次 −1pt）→ 按权重截断（保留前 trimRatio）
 * → 请求拆页。高度判定乘 safetyFactor，横向乘 widthSafety（衬线主题更保守）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FitEngine {

    private final TextWrapper wrapper;

    private final TeachPptProperties properties;

    public record Slot(double x, double y, double w, double h, double inset,
                       double basePt, double minPt, TextOp.FontRole fontRole) {

        public static Slot of(double x, double y, double w, double h, double basePt, double minPt) {
            return new Slot(x, y, w, h, 0, basePt, minPt, TextOp.FontRole.BODY);
        }

        public Slot withFontRole(TextOp.FontRole role) {
            return new Slot(x, y, w, h, inset, basePt, minPt, role);
        }

        public Slot withInset(double value) {
            return new Slot(x, y, w, h, value, basePt, minPt, fontRole);
        }
    }

    public record Paragraph(List<TextRun> runs, double weight, int level) {

        public static Paragraph of(String text) {
            return new Paragraph(InlineMarkup.parse(text), 5, 1);
        }

        public static Paragraph of(List<TextRun> runs) {
            return new Paragraph(runs, 5, 1);
        }
    }

    public record LayoutResult(List<TextWrapper.Line> lines, double usedHeight, boolean fits) {}

    public record FitResult(double sizePt, LayoutResult layout, boolean trimmed, boolean needsSplit) {

        public static FitResult needsSplit(double basePt) {
            return new FitResult(basePt, null, false, true);
        }
    }

    /** 横向安全系数：衬线主题（java-minimal）0.90，其余 0.96，从配置读取 */
    public double widthSafety(ThemeToken theme) {
        return theme != null && theme.isSerif()
                ? properties.getFit().getSerifWidthSafety()
                : properties.getFit().getWidthSafety();
    }

    public double safetyFactor() {
        return properties.getFit().getSafetyFactor();
    }

    /** 按给定字号排版并判定是否装入槽位 */
    public LayoutResult layout(Slot slot, List<Paragraph> paragraphs, double sizePt,
                               double lineHeight, boolean baseBold, double widthSafety) {
        double effectiveWidth = (slot.w() - 2 * slot.inset()) * widthSafety;
        double budget = (slot.h() - 2 * slot.inset()) * safetyFactor();
        List<TextWrapper.Line> lines = new ArrayList<>();
        for (Paragraph paragraph : paragraphs) {
            lines.addAll(wrapper.wrap(paragraph.runs(), effectiveWidth, sizePt,
                    slot.fontRole(), baseBold, true));
        }
        double usedHeight = lines.size() * sizePt * lineHeight;
        return new LayoutResult(lines, usedHeight, usedHeight <= budget);
    }

    /** 三档降级 */
    public FitResult fit(Slot slot, List<Paragraph> paragraphs, double lineHeight,
                         boolean baseBold, double widthSafety) {
        double basePt = slot.basePt();
        double minPt = Math.max(slot.minPt(), 6);
        // 档 1：基准字号最多降 minShrink 次
        double floor = Math.max(minPt, basePt - properties.getFit().getMinShrink());
        for (double size = basePt; size >= floor; size -= 1) {
            LayoutResult laid = layout(slot, paragraphs, size, lineHeight, baseBold, widthSafety);
            if (laid.fits()) {
                return new FitResult(size, laid, false, false);
            }
        }
        // 档 2：按 weight 截断后重试（只对多条要点生效）
        List<Paragraph> trimmed = trimByWeight(paragraphs, properties.getFit().getTrimRatio());
        if (trimmed.size() < paragraphs.size()) {
            for (double size = basePt; size >= minPt; size -= 1) {
                LayoutResult laid = layout(slot, trimmed, size, lineHeight, baseBold, widthSafety);
                if (laid.fits()) {
                    log.warn("内容超槽位，按权重截断 {} -> {} 条", paragraphs.size(), trimmed.size());
                    return new FitResult(size, laid, true, false);
                }
            }
        }
        // 档 3：请求拆页
        return FitResult.needsSplit(basePt);
    }

    /** 按 weight 降序保留前 ceil(n×ratio) 条（最少 2 条），保持原始相对顺序 */
    public List<Paragraph> trimByWeight(List<Paragraph> paragraphs, double ratio) {
        if (paragraphs.size() <= 2) {
            return paragraphs;
        }
        int keep = Math.max(2, (int) Math.ceil(paragraphs.size() * ratio));
        if (keep >= paragraphs.size()) {
            return paragraphs;
        }
        List<Integer> indexes = new ArrayList<>();
        for (int i = 0; i < paragraphs.size(); i++) {
            indexes.add(i);
        }
        indexes.sort(Comparator.comparingDouble((Integer i) -> paragraphs.get(i).weight()).reversed());
        Set<Integer> keptIndexes = new HashSet<>(indexes.subList(0, keep));
        List<Paragraph> kept = new ArrayList<>();
        for (int i = 0; i < paragraphs.size(); i++) {
            if (keptIndexes.contains(i)) {
                kept.add(paragraphs.get(i));
            }
        }
        return kept;
    }
}