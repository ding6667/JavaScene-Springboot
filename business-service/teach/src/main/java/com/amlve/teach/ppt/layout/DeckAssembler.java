package com.amlve.teach.ppt.layout;

import com.amlve.teach.ppt.model.LayoutType;
import com.amlve.teach.ppt.model.Slide;
import com.amlve.teach.ppt.model.SlideDeck;
import com.amlve.teach.ppt.model.draw.DrawOp;
import com.amlve.teach.ppt.theme.ThemeToken;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 两阶段组装（设计文档 5.7）：
 * 阶段 1 逐页渲染（允许拆页，此时不知道总页数）；
 * 阶段 2 flatten 后由 PageDecorator 统一追加背景/页脚/页码。
 * 预览与 pptx 共用本组件产出的同一份 finalPages。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DeckAssembler {

    private final LayoutRegistry registry;

    private final BlockNormalizer normalizer;

    private final PageDecorator decorator;

    public AssembledDeck assemble(SlideDeck deck, ThemeToken theme) {
        Set<String> loggedTypes = new HashSet<>();
        List<PageContent> pages = new ArrayList<>();
        List<String> notes = new ArrayList<>();
        List<LayoutType> origins = new ArrayList<>();
        int slideIndex = 0;
        int lastSlideStart = 0;
        LayoutType lastSlideLayout = null;

        for (Slide slide : deck.getSlides()) {
            Slide normalized = normalizer.normalize(slide, loggedTypes);
            RenderContext ctx = new RenderContext(deck.getTitle(), slideIndex++);
            List<PageContent> rendered;
            try {
                rendered = registry.get(normalized.getLayout()).render(normalized, theme, ctx);
            } catch (Exception e) {
                log.warn("版式 [{}] 渲染异常，降级 BULLETS 重试: {}", slide.getLayout(), e.getMessage(), e);
                Slide fallback = normalizer.normalize(withLayout(slide, LayoutType.BULLETS), loggedTypes);
                rendered = registry.get(LayoutType.BULLETS).render(fallback, theme, ctx);
            }
            if (rendered == null || rendered.isEmpty()) {
                continue;
            }
            lastSlideStart = pages.size();
            lastSlideLayout = slide.getLayout();
            for (int i = 0; i < rendered.size(); i++) {
                pages.add(rendered.get(i));
                notes.add(i == 0 ? slide.getNotes() : null);
                origins.add(slide.getLayout());
            }
        }

        int total = pages.size();
        List<List<DrawOp>> finalPages = new ArrayList<>(total);
        for (int i = 0; i < total; i++) {
            PageContent page = pages.get(i);
            boolean showPageNo = resolveShowPageNo(page, origins.get(i),
                    i == total - 1 && i >= lastSlideStart && lastSlideLayout == LayoutType.SUMMARY);
            List<DrawOp> ops = new ArrayList<>(decorator.background(theme));
            ops.addAll(page.ops());
            ops.addAll(decorator.foreground(page.footer(), showPageNo, i + 1, total, theme));
            finalPages.add(ops);
        }
        return new AssembledDeck(finalPages, notes);
    }

    /** null=未显式给出：默认 true；COVER 恒 false；末页 SUMMARY 默认 false */
    private boolean resolveShowPageNo(PageContent page, LayoutType origin, boolean isLastSummary) {
        if (page.showPageNo() != null) {
            return page.showPageNo();
        }
        if (origin == LayoutType.COVER) {
            return false;
        }
        return !isLastSummary;
    }

    private Slide withLayout(Slide slide, LayoutType layout) {
        Slide copy = new Slide();
        copy.setLayout(layout);
        copy.setTitle(slide.getTitle());
        copy.setSubtitle(slide.getSubtitle());
        copy.setBlocks(slide.getBlocks());
        copy.setFooter(slide.getFooter());
        copy.setNotes(slide.getNotes());
        copy.setShowPageNo(slide.getShowPageNo());
        return copy;
    }
}