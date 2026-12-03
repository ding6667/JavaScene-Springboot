package com.amlve.teach.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ThemeCopyRequest {

    @NotBlank(message = "来源主题不能为空")
    private String sourceCode;

    @NotBlank(message = "主题名称不能为空")
    @Size(max = 128, message = "主题名称不能超过128字")
    private String name;
}
