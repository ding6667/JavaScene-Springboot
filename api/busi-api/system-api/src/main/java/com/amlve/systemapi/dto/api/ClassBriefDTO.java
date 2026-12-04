package com.amlve.systemapi.dto.api;

import lombok.Data;

/**
 * 班级简要信息，供 data-service / teach 做归属校验与维度回填。
 */
@Data
public class ClassBriefDTO {

    private Long classId;

    private String className;

    private String grade;

    private Long teacherId;

    private String teacherName;

    private Integer studentCount;

    private Long courseId;
}
