package com.amlve.agentqa.service.impl;

import com.amlve.agentqa.dto.context.ContextMessage;
import com.amlve.agentqa.service.QaContextManager;
import com.amlve.agentqaapi.dto.request.QaAnswerRequest;
import com.amlve.agentqaapi.dto.response.QaTurnResult;
import com.amlve.agentqaapi.dto.response.QaWorkflowAnswerVO;
import com.amlve.agentqaapi.service.QAAgentClient;
import com.amlve.agentqaapi.service.QaAgent;
import com.amlve.common.constant.ErrorCodeConstant;
import com.amlve.common.constant.ErrorMessageConstant;
import com.amlve.common.exception.BusinessException;
import com.amlve.common.request.Result;
import com.amlve.knowledgeapi.dto.request.QaRecordSaveRequest;
import com.amlve.knowledgeapi.service.KnowledgeQaRecordApi;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.UUID;

/**
 * 答疑智能体实现：只负责多轮上下文（Redis）与 Dify 调用。
 * <p>
 * 分层整改后本类不再持有数据库、不再做教材校验与知识点归因：
 * <ul>
 *     <li>同步答疑：knowledge 调用 {@link #answerTurn}，拿到答案后由 knowledge 校验并落库；</li>
 *     <li>流式答疑：本服务累积完整答案后调用 knowledge 的落库接口，客户端断开则不落库；</li>
 *     <li>多轮上下文仍是 Redis 短期缓存（30 分钟 TTL），不是事实库。</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QaAgentImpl implements QaAgent {

    /**
     * 一轮问答的过程态，从 beginTurn 传到 finishTurn。
     */
    public record QaTurn(Long userId, Long chapterId, String sessionId, int roundNo,
                         String question, String prompt, long startTime) {
    }

    /**
     * 提示词里历史段的引导语
     */
    private static final String HISTORY_HEADER =
            "以下是本会话此前的对话，只用于理解指代（如\"它\"\"这一段\"），不要复述历史内容：";

    private final QaContextManager contextManager;

    private final QAAgentClient qaAgentClient;

    private final KnowledgeQaRecordApi knowledgeQaRecordApi;

    @Override
    public QaTurnResult answerTurn(QaAnswerRequest request) {
        if (request == null || !StringUtils.hasText(request.getQuestion())) {
            throw new BusinessException(ErrorMessageConstant.QA_QUESTION_EMPTY);
        }
        QaTurn turn = beginTurn(request.getUserId(), request.getChapterId(),
                request.getSessionId(), request.getQuestion());
        Result<QaWorkflowAnswerVO> workflowResult =
                qaAgentClient.answer(chapterKeyOf(turn), turn.prompt());
        return finishTurn(turn, unwrap(workflowResult));
    }

    /**
     * 开始一轮问答：定会话ID → 取轮次 → 读上下文 → 拼工作流入参
     */
    public QaTurn beginTurn(Long userId, Long chapterId, String sessionId, String question) {
        if (userId == null) {
            throw new BusinessException(ErrorMessageConstant.NOT_LOGGED_IN_RETRY);
        }
        if (!StringUtils.hasText(question)) {
            throw new BusinessException(ErrorMessageConstant.QA_QUESTION_EMPTY);
        }
        String resolvedSessionId = StringUtils.hasText(sessionId)
                ? sessionId.trim() : UUID.randomUUID().toString().replace("-", "");
        // Redis 计数器为主；计数归零时用 knowledge 的库内最大轮次校正
        int roundNo = contextManager.nextRoundNo(resolvedSessionId,
                maxRoundNoInDb(resolvedSessionId));
        List<ContextMessage> context = contextManager.getContext(userId, chapterId);
        String prompt = buildPrompt(context, question);
        log.info("答疑开始: userId={}, chapterId={}, sessionId={}, roundNo={}, 历史消息={}条",
                userId, chapterId, resolvedSessionId, roundNo, context.size());
        return new QaTurn(userId, chapterId, resolvedSessionId, roundNo, question, prompt,
                System.currentTimeMillis());
    }

    /**
     * 结束一轮问答：校验答案非空 → 追加上下文 → 返回答案与运行元数据。
     * <p>
     * 不落库；同步通道由 knowledge 落库，流式通道由 {@link #finishStreamTurn} 调 knowledge。
     */
    public QaTurnResult finishTurn(QaTurn turn, QaWorkflowAnswerVO result) {
        String answer = result == null ? null : result.getAnswer();
        if (!StringUtils.hasText(answer)) {
            log.error("答疑未产出有效答案，不追加上下文: sessionId={}, roundNo={}",
                    turn.sessionId(), turn.roundNo());
            throw new BusinessException(ErrorMessageConstant.QA_ANSWER_EMPTY);
        }
        int responseTime = (int) (System.currentTimeMillis() - turn.startTime());
        contextManager.appendRound(turn.userId(), turn.chapterId(), turn.question(), answer);

        QaTurnResult turnResult = new QaTurnResult();
        turnResult.setAnswer(answer);
        turnResult.setSessionId(turn.sessionId());
        turnResult.setRoundNo(turn.roundNo());
        turnResult.setDifyMessageId(result.getDifyMessageId());
        turnResult.setTokensUsed(result.getTokensUsed());
        turnResult.setResponseTime(responseTime);
        log.info("答疑完成: sessionId={}, roundNo={}, 耗时={}ms, tokens={}",
                turn.sessionId(), turn.roundNo(), responseTime, result.getTokensUsed());
        return turnResult;
    }

    /**
     * 问 knowledge 该会话已有的最大轮次，只作为 Redis 计数归零时的水位参照。
     * 查询失败按 0 处理：拿不到水位也要让学生问得出去。
     */
    private int maxRoundNoInDb(String sessionId) {
        try {
            Result<Integer> result = knowledgeQaRecordApi.maxRoundNo(sessionId);
            if (result == null || result.getCode() != ErrorCodeConstant.SUCCESS || result.getData() == null) {
                return 0;
            }
            return result.getData();
        } catch (Exception e) {
            log.warn("查询会话最大轮次失败，本轮次不做水位校正: sessionId={}, err={}",
                    sessionId, e.getMessage());
            return 0;
        }
    }

    /**
     * 流式答疑收尾：累积成完整答案后追加上下文，并调用 knowledge 落库。
     * <p>
     * 落库失败只记 error，不影响学生已拿到的答案；客户端中途断开时本方法不会被调用。
     */
    public QaTurnResult finishStreamTurn(QaTurn turn, String answer) {
        QaTurnResult result = finishTurn(turn, new QaWorkflowAnswerVO(answer, null, null, null));
        saveToKnowledge(turn, result);
        return result;
    }

    /**
     * 流式结束后的一次普通 Feign 落库；不做 SSE 中继
     */
    private void saveToKnowledge(QaTurn turn, QaTurnResult result) {
        try {
            QaRecordSaveRequest request = new QaRecordSaveRequest();
            request.setUserId(turn.userId());
            request.setChapterId(turn.chapterId());
            request.setSessionId(turn.sessionId());
            request.setRoundNo(turn.roundNo());
            request.setQuestion(turn.question());
            request.setAnswer(result.getAnswer());
            request.setDifyMessageId(result.getDifyMessageId());
            request.setTokensUsed(result.getTokensUsed());
            request.setResponseTime(result.getResponseTime());
            Result<Long> saved = knowledgeQaRecordApi.save(request);
            if (saved == null || saved.getCode() != ErrorCodeConstant.SUCCESS) {
                log.error("问答记录落库失败: sessionId={}, roundNo={}, message={}",
                        turn.sessionId(), turn.roundNo(), saved == null ? "无响应" : saved.getMessage());
            }
        } catch (Exception e) {
            log.error("问答记录落库失败，本轮不会出现在历史记录里: sessionId={}, roundNo={}",
                    turn.sessionId(), turn.roundNo(), e);
        }
    }

    private String buildPrompt(List<ContextMessage> context, String question) {
        if (context.isEmpty()) {
            return question;
        }
        StringBuilder prompt = new StringBuilder(HISTORY_HEADER);
        for (ContextMessage message : context) {
            prompt.append('\n').append(message.getRole()).append(": ").append(message.getContent());
        }
        prompt.append("\nuser: ").append(question);
        return prompt.toString();
    }

    private String chapterKeyOf(QaTurn turn) {
        return turn.chapterId() == null ? null : String.valueOf(turn.chapterId());
    }

    private QaWorkflowAnswerVO unwrap(Result<QaWorkflowAnswerVO> result) {
        if (result == null) {
            throw new BusinessException(ErrorMessageConstant.AGENT_UNAVAILABLE);
        }
        if (result.getCode() != ErrorCodeConstant.SUCCESS) {
            throw new BusinessException(ErrorMessageConstant.AGENT_UNAVAILABLE);
        }
        return result.getData();
    }
}
