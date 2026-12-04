package com.amlve.agentanalysisapi.dto;

import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/**
 * 学情智能体输入：由 data-service 组装好的确定性指标快照。
 * <p>
 * 智能体只消费本结构，不再自行查库或算指标。
 */
@Data
public class StatsPayload {

    /** STUDENT / CLASS */
    private String scope;

    private String targetName;

    private String chapterName;

    private Window window;

    private Overview overview;

    private List<PointStat> points;

    private List<TrendPoint> trend;

    private List<StudentRank> weakStudents;

    private List<WrongTop> wrongTop;

    @Data
    public static class Window {
        private LocalDate start;
        private LocalDate end;
    }

    @Data
    public static class Overview {
        private Double masterRate;
        private Double correctRate;
        private Integer answerCount;
        private Integer activeDays;
        private Integer studentCount;
    }

    @Data
    public static class PointStat {
        private Long pointId;
        private String pointName;
        private Long chapterId;
        private Integer total;
        private Integer correct;
        private Double accuracy;
        private Double mastery;
        private Double weight;
        private Boolean weak;
    }

    @Data
    public static class TrendPoint {
        private String bucket;
        private Double accuracy;
    }

    @Data
    public static class StudentRank {
        private Long studentId;
        private String name;
        private Double masterRate;
        private Integer answerCount;
    }

    @Data
    public static class WrongTop {
        private Long pointId;
        private Integer wrongCount;
        private List<Long> sampleQuestionIds;
    }
}
