package com.amlve.knowledgeapi.dto.request;

import com.amlve.common.constant.ErrorMessageConstant;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 学生答疑请求（knowledge 对外入口）。
 */
@Data
public class QaAskRequest {

    @NotBlank(message = ErrorMessageConstant.QA_QUESTION_EMPTY)
    @Size(max = 2000, message = ErrorMessageConstant.QA_QUESTION_TOO_LONG)
    private String question;

    private Long chapterId;

    @Size(max = 64, message = ErrorMessageConstant.QA_SESSION_STALE)
    private String sessionId;
}
