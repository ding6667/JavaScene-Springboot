package com.amlve.teach.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ThemeStatusRequest {

    /** true=启用，false=停用（本期不做物理删除） */
    @NotNull(message = "状态不能为空")
    private Boolean active;
}
