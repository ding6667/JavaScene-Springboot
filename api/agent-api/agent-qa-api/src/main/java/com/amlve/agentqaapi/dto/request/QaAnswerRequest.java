package com.amlve.agentqaapi.dto.request;

import lombok.Data;

/**
 * agent-qa 内部多轮答疑请求：由 knowledge 传入，agent-qa 负责上下文 + Dify。
 */
@Data
public class QaAnswerRequest {
    private Long userId;
    private Long chapterId;
    private String sessionId;
    private String question;
}
