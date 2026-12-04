package com.amlve.monitorapi.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 操作/异常日志上报请求。
 */
@Data
public class MonitorLogReport {

    @NotBlank(message = "服务名不能为空")
    @Size(max = 64, message = "服务名不能超过64个字符")
    private String serviceName;

    @Size(max = 2000, message = "操作内容不能超过2000个字符")
    private String operateContent;

    @Size(max = 32, message = "requestId不能超过32个字符")
    private String requestId;

    @Size(max = 2000, message = "错误信息不能超过2000个字符")
    private String errorInfo;

    @Pattern(regexp = "INFO|WARN|ERROR", message = "level只能是INFO/WARN/ERROR")
    private String level = "INFO";

    @Min(value = 0, message = "耗时不能为负数")
    @Max(value = 3600000, message = "耗时不能超过3600000毫秒")
    private Long costMs;

    private Boolean agentCall = Boolean.FALSE;
}
