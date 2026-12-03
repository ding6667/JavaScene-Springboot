package com.amlve.teach.ppt.layout;

import com.amlve.teach.ppt.model.LayoutType;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** layout → renderer 注册表，Spring 自动收集；缺实现降级 BULLETS */
@Slf4j
@Component
public class LayoutRegistry {

    private final Map<LayoutType, LayoutRenderer> renderers = new EnumMap<>(LayoutType.class);

    public LayoutRegistry(List<LayoutRenderer> rendererList) {
        for (LayoutRenderer renderer : rendererList) {
            renderers.put(renderer.layout(), renderer);
        }
    }

    public LayoutRenderer get(LayoutType layout) {
        LayoutRenderer renderer = renderers.get(layout);
        if (renderer == null) {
            log.warn("版式 [{}] 无渲染实现，降级 BULLETS", layout);
            renderer = renderers.get(LayoutType.BULLETS);
        }
        return renderer;
    }
}