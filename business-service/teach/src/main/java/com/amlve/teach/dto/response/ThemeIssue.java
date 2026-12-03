package com.amlve.teach.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 主题校验/预览的字段级错误或警告 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ThemeIssue {

    private String code;

    private String field;

    private String message;
}
