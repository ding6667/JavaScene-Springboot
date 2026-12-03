package com.amlve.teach.ppt.model;

import lombok.extern.slf4j.Slf4j;

import java.util.Locale;

/**
 * 语义版式白名单（9 业务版式 + 1 兜底）。
 * 未知值一律降级 BULLETS 并记 warn，不抛异常，避免整单失败。
 */
@Slf4j
public enum LayoutType {
    COVER, AGENDA, DEFINITION, RULE, CODE, COMPARE, MISTAKE, QUIZ, SUMMARY, BULLETS;

    public static LayoutType parseOrFallback(String raw) {
        if (raw != null) {
            String normalized = raw.trim().toUpperCase(Locale.ROOT);
            for (LayoutType type : values()) {
                if (type.name().equals(normalized)) {
                    return type;
                }
            }
        }
        log.warn("未知 PPT 版式 [{}]，降级为 BULLETS", raw);
        return BULLETS;
    }
}