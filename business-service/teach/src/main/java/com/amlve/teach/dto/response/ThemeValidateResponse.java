package com.amlve.teach.dto.response;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/** 令牌校验结果：始终 200，用 valid 表达结果，便于表单一次性标红所有字段 */
@Data
public class ThemeValidateResponse {

    private boolean valid;

    private List<ThemeIssue> errors = new ArrayList<>();

    private List<ThemeIssue> warnings = new ArrayList<>();

    /** 归一化后的合并令牌（失败时也返回，便于前端回显） */
    private JsonNode tokens;
}
