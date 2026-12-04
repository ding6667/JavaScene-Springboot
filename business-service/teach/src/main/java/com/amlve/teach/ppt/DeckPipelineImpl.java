package com.amlve.teach.ppt;

import com.amlve.teach.ppt.model.SlideDeck;
import com.amlve.teach.ppt.parse.ModelDeckParser;
import com.amlve.teach.ppt.render.PptxSlideRenderer;
import com.amlve.teach.ppt.theme.PptThemeResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 门面实现：slides 单路径。解析失败返回 null，由调用方按原语义报错/等待补生成。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DeckPipelineImpl implements DeckPipeline {

    private final ModelDeckParser modelDeckParser;

    private final PptThemeResolver pptThemeResolver;

    private final PptxSlideRenderer pptxSlideRenderer;

    @Override
    public SlideDeck parse(String slidesJson, String themeCode) {
        if (!StringUtils.hasText(slidesJson)) {
            return null;
        }
        try {
            return modelDeckParser.parse(slidesJson, themeCode);
        } catch (Exception e) {
            log.warn("slides JSON 解析失败: {}", e.getMessage());
            return null;
        }
    }

    @Override
    public RenderResult render(SlideDeck deck, String themeCode) {
        if (deck == null) {
            return RenderResult.noContent();
        }
        return pptxSlideRenderer.render(deck, pptThemeResolver.resolve(themeCode));
    }

    @Override
    public DeckResult build(String slidesJson, String themeCode) {
        SlideDeck deck = null;
        try {
            deck = parse(slidesJson, themeCode);
            if (deck == null) {
                return new DeckResult(null, RenderResult.noContent());
            }
            return new DeckResult(deck, render(deck, themeCode));
        } catch (Exception e) {
            log.error("PPT 生成门面异常: {}", e.getMessage(), e);
            return new DeckResult(deck, new RenderResult(null, 0,
                    deck == null ? DeckStatus.NO_CONTENT : DeckStatus.RENDER_FAILED, e.getMessage()));
        }
    }
}
