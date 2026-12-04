package com.amlve.agentqaapi.service;

import com.amlve.agentqaapi.dto.request.QaAnswerRequest;
import com.amlve.agentqaapi.dto.response.QaTurnResult;

/**
 * 答疑智能体内部编排接口（agent-qa 本地实现）。
 * <p>
 * 只负责多轮上下文与 Dify 调用；qa_record 的读写归 knowledge。
 */
public interface QaAgent {

    /**
     * 单轮答疑：读 Redis 上下文 → 调 Dify → 追加上下文，返回答案与运行元数据。
     */
    QaTurnResult answerTurn(QaAnswerRequest request);
}
