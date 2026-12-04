package com.amlve.agentqaapi.dto.response;

import lombok.Data;

/**
 * agent-qa 单轮答疑结果：只含答案与运行元数据，不含持久化字段。
 */
@Data
public class QaTurnResult {
    private String answer;
    private String sessionId;
    private Integer roundNo;
    private String difyMessageId;
    private Integer tokensUsed;
    private Integer responseTime;
}
