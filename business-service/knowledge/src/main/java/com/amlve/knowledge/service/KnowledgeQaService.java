package com.amlve.knowledge.service;

import com.amlve.agentqaapi.dto.request.QARequest;
import com.amlve.agentqaapi.dto.request.QaHistoryQueryRequest;
import com.amlve.agentqaapi.dto.response.QAResponse;
import com.amlve.agentqaapi.dto.response.QaHistoryVO;
import com.amlve.common.request.PageResult;
import com.amlve.common.request.Result;
import com.amlve.knowledgeapi.dto.request.QaRecordSaveRequest;

/**
 * 答疑业务（原 agent-qa 的 QaAgent 业务面迁入 knowledge）。
 */
public interface KnowledgeQaService {

    Result<QAResponse> ask(Long userId, QARequest request);

    Result<PageResult<QaHistoryVO>> history(Long userId, QaHistoryQueryRequest request);

    Result<Long> saveRecord(QaRecordSaveRequest request);

    int maxRoundNo(String sessionId);
}
