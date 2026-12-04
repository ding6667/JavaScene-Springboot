package com.amlve.agentanalysisapi.dto;

import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 学情智能体输出：Dify 工作流返回的严格 JSON。
 * <p>
 * 智能体只负责产出本结构，不落库；由 data-service 校验并持久化。
 */
@Data
public class ReportDraft {

    private String learningReport;

    private String interventionSuggest;

    private List<WeakPointInsight> weakPointInsights;

    private List<RecommendedResource> recommendedResources;

    @Data
    public static class WeakPointInsight {
        private Long pointId;
        private String diagnosis;
        private List<String> actions;
    }

    @Data
    public static class RecommendedResource {
        /** CHAPTER / QUESTION ... */
        private String type;
        private Long refId;
        private String title;
        private String reason;
        private Map<String, Object> extra;
    }
}
