package com.amlve.common.request;

import com.amlve.common.constant.ErrorCodeConstant;
import com.amlve.common.constant.ErrorMessageConstant;
import lombok.Data;
import org.slf4j.MDC;

@Data
public class Result<T> {
    private int code;
    private String message;
    private T data;
    /** 响应时间戳（毫秒） */
    private long timestamp;
    /** 请求链路 ID，取自 MDC；无请求上下文时为 null */
    private String requestId;

    public Result() {
        this.timestamp = System.currentTimeMillis();
        this.requestId = MDC.get("requestId");
    }

    public Result(int code, String message) {
        this();
        this.code = code;
        this.message = message;
    }

    public Result(int code, String message, T data) {
        this(code, message);
        this.data = data;
    }

    public static <T> Result<T> success(T data) {
        return new Result<>(ErrorCodeConstant.SUCCESS, ErrorMessageConstant.SUCCESS_MSG, data);
    }

    public static <T> Result<T> success(String message, T data) {
        return new Result<>(ErrorCodeConstant.SUCCESS, message, data);
    }

    public static <T> Result<T> error(int code, String message) {
        return new Result<>(code, message);
    }

    public static <T> Result<T> error(String message) {
        return new Result<>(ErrorCodeConstant.ERROR, message);
    }


}
