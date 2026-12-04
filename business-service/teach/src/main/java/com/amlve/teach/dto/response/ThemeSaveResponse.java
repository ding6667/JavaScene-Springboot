package com.amlve.teach.dto.response;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/** 主题保存结果：themeCode + 新版本 + 非阻断警告 */
@Data
public class ThemeSaveResponse {

    private String themeCode;

    private Integer version;

    private List<ThemeIssue> warnings = new ArrayList<>();
}
