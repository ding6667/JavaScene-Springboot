package com.amlve.knowledge.service.impl;

import com.amlve.agentqaapi.dto.request.QARequest;
import com.amlve.agentqaapi.dto.request.QaAnswerRequest;
import com.amlve.agentqaapi.dto.request.QaHistoryQueryRequest;
import com.amlve.agentqaapi.dto.response.QAResponse;
import com.amlve.agentqaapi.dto.response.QaHistoryVO;
import com.amlve.agentqaapi.dto.response.QaTurnResult;
import com.amlve.agentqaapi.service.QaAnswerApi;
import com.amlve.common.constant.ErrorCodeConstant;
import com.amlve.common.constant.ErrorMessageConstant;
import com.amlve.common.exception.BusinessException;
import com.amlve.common.request.PageResult;
import com.amlve.common.request.Result;
import com.amlve.knowledge.mapper.QaRecordMapper;
import com.amlve.knowledge.service.KnowledgeQaService;
import com.amlve.knowledge.tableEnt.QaRecord;
import com.amlve.knowledgeapi.dto.request.KnowledgeVerifyRequest;
import com.amlve.knowledgeapi.dto.request.QaRecordSaveRequest;
import com.amlve.knowledgeapi.dto.response.KnowledgePointDTO;
import com.amlve.knowledgeapi.dto.response.KnowledgeVerifyResponse;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * 答疑业务实现：问答记录归 knowledge，agent-qa 只做 Dify 编排。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeQaServiceImpl implements KnowledgeQaService {

    /**
     * knowledge_points 列宽 varchar(500)
     */
    private static final int KNOWLEDGE_POINTS_MAX_LENGTH = 500;

    /**
     * 历史问答单页上限
     */
    private static final int MAX_HISTORY_PAGE_SIZE = 100;

    private final QaAnswerApi qaAnswerApi;

    private final QaRecordMapper qaRecordMapper;

    /**
     * 复用 knowledge 自己的章节校验与知识点查询（同库，不跨服务）
     */
    private final KnowledgeChapterServiceImpl knowledgeChapterService;

    @Override
    public Result<QAResponse> ask(Long userId, QARequest request) {
        if (request == null || !StringUtils.hasText(request.getQuestion())) {
            throw new BusinessException(ErrorMessageConstant.QA_QUESTION_EMPTY);
        }
        QaAnswerRequest answerRequest = new QaAnswerRequest();
        answerRequest.setUserId(userId);
        answerRequest.setChapterId(request.getChapterId());
        answerRequest.setSessionId(request.getSessionId());
        answerRequest.setQuestion(request.getQuestion());

        QaTurnResult turn = unwrapTurn(qaAnswerApi.answer(answerRequest));

        KnowledgeVerifyResponse verify = verifyAgainstTextbook(request.getChapterId(), turn.getAnswer());
        String knowledgePoints = matchKnowledgePoints(request.getChapterId(), turn.getAnswer());
        QAResponse response = buildResponse(turn, verify, knowledgePoints);
        saveRecord(userId, request.getChapterId(), turn.getSessionId(), turn.getRoundNo(),
                request.getQuestion(), turn.getAnswer(), turn.getDifyMessageId(),
                turn.getTokensUsed(), turn.getResponseTime(), verify, knowledgePoints);
        return Result.success(response);
    }

    @Override
    public Result<PageResult<QaHistoryVO>> history(Long userId, QaHistoryQueryRequest request) {
        if (userId == null) {
            throw new BusinessException(ErrorMessageConstant.NOT_LOGGED_IN_RETRY);
        }
        QaHistoryQueryRequest query = request == null ? new QaHistoryQueryRequest() : request;
        int pageNum = query.getPageNum() == null || query.getPageNum() < 1 ? 1 : query.getPageNum();
        int pageSize = query.getPageSize() == null || query.getPageSize() < 1
                ? 10 : Math.min(query.getPageSize(), MAX_HISTORY_PAGE_SIZE);

        LambdaQueryWrapper<QaRecord> wrapper = Wrappers.<QaRecord>lambdaQuery()
                .eq(QaRecord::getUserId, userId)
                .eq(query.getChapterId() != null, QaRecord::getChapterId, query.getChapterId());
        if (StringUtils.hasText(query.getSessionId())) {
            wrapper.eq(QaRecord::getSessionId, query.getSessionId().trim())
                    .orderByAsc(QaRecord::getRoundNo);
        } else {
            wrapper.orderByDesc(QaRecord::getCreateTime).orderByDesc(QaRecord::getId);
        }

        Page<QaRecord> pageData = qaRecordMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        List<QaHistoryVO> records = pageData.getRecords().stream().map(this::toHistoryVO)
                .collect(Collectors.toList());
        PageResult<QaHistoryVO> result = new PageResult<>();
        result.setRecords(records);
        result.setTotal(pageData.getTotal());
        result.setCurrent(pageData.getCurrent());
        result.setSize(pageData.getSize());
        log.info("查询问答历史: userId={}, chapterId={}, sessionId={}, 命中={}条/共{}条",
                userId, query.getChapterId(), query.getSessionId(), records.size(), pageData.getTotal());
        return Result.success(result);
    }

    @Override
    public Result<Long> saveRecord(QaRecordSaveRequest request) {
        if (request == null || !StringUtils.hasText(request.getAnswer())) {
            throw new BusinessException(ErrorMessageConstant.QA_ANSWER_EMPTY);
        }
        Long id = saveRecord(request.getUserId(), request.getChapterId(), request.getSessionId(),
                request.getRoundNo(), request.getQuestion(), request.getAnswer(),
                request.getDifyMessageId(), request.getTokensUsed(), request.getResponseTime(),
                verifyAgainstTextbook(request.getChapterId(), request.getAnswer()),
                matchKnowledgePoints(request.getChapterId(), request.getAnswer()));
        return Result.success(id);
    }

    private Long saveRecord(Long userId, Long chapterId, String sessionId, Integer roundNo,
                            String question, String answer, String difyMessageId,
                            Integer tokensUsed, Integer responseTime,
                            KnowledgeVerifyResponse verify, String knowledgePoints) {
        try {
            QaRecord record = new QaRecord();
            record.setUserId(userId);
            record.setChapterId(chapterId);
            record.setSessionId(sessionId);
            record.setRoundNo(roundNo);
            record.setQuestion(question);
            record.setAnswer(answer);
            record.setKnowledgePoints(knowledgePoints);
            record.setReferenceText(verify == null || !StringUtils.hasText(verify.getStandardAnswer())
                    ? null : verify.getStandardAnswer());
            record.setIsTextbookMatch(verify == null || verify.getIsMatch() == null
                    ? null : (Boolean.TRUE.equals(verify.getIsMatch()) ? 1 : 0));
            record.setDifyMessageId(difyMessageId);
            record.setTokensUsed(tokensUsed);
            record.setResponseTime(responseTime);
            qaRecordMapper.insert(record);
            if (record.getId() == null) {
                log.warn("问答记录未取到自增主键: sessionId={}, roundNo={}", sessionId, roundNo);
            }
            return record.getId();
        } catch (Exception e) {
            log.error("问答记录落库失败: sessionId={}, roundNo={}", sessionId, roundNo, e);
            return null;
        }
    }

    @Override
    public int maxRoundNo(String sessionId) {
        if (!StringUtils.hasText(sessionId)) {
            return 0;
        }
        try {
            Integer max = qaRecordMapper.selectMaxRoundNo(sessionId);
            return max == null ? 0 : max;
        } catch (Exception e) {
            log.warn("查询会话最大轮次失败，返回 0: sessionId={}, err={}", sessionId, e.getMessage());
            return 0;
        }
    }

    private QAResponse buildResponse(QaTurnResult turn, KnowledgeVerifyResponse verify,
                                     String knowledgePoints) {
        QAResponse response = new QAResponse();
        response.setAnswer(turn.getAnswer());
        response.setSessionId(turn.getSessionId());
        response.setRoundNo(turn.getRoundNo());
        response.setKnowledgePoints(knowledgePoints);
        response.setReferences(verify == null || !StringUtils.hasText(verify.getStandardAnswer())
                ? Collections.emptyList() : List.of(verify.getStandardAnswer()));
        response.setHitRate(verify == null ? null : verify.getHitRate());
        response.setIsTextbookMatch(verify == null ? null : verify.getIsMatch());
        return response;
    }

    private QaTurnResult unwrapTurn(Result<QaTurnResult> result) {
        if (result == null || result.getCode() != ErrorCodeConstant.SUCCESS || result.getData() == null) {
            throw new BusinessException(ErrorMessageConstant.AGENT_UNAVAILABLE);
        }
        return result.getData();
    }

    private KnowledgeVerifyResponse verifyAgainstTextbook(Long chapterId, String answer) {
        if (chapterId == null || !StringUtils.hasText(answer)) {
            return null;
        }
        try {
            KnowledgeVerifyRequest request = new KnowledgeVerifyRequest();
            request.setChapterId(chapterId);
            request.setAiAnswer(answer);
            Result<KnowledgeVerifyResponse> result = knowledgeChapterService.verify(request);
            if (result == null || result.getCode() != ErrorCodeConstant.SUCCESS) {
                log.warn("教材校验未通过，本轮不判是否超纲: chapterId={}, message={}", chapterId,
                        result == null ? "无响应" : result.getMessage());
                return null;
            }
            return result.getData();
        } catch (Exception e) {
            log.warn("教材校验不可用，本轮不判是否超纲: chapterId={}, err={}", chapterId, e.getMessage());
            return null;
        }
    }

    private String matchKnowledgePoints(Long chapterId, String answer) {
        if (chapterId == null || !StringUtils.hasText(answer)) {
            return null;
        }
        try {
            Result<List<KnowledgePointDTO>> result = knowledgeChapterService.listPointsByChapter(chapterId);
            if (result == null || result.getCode() != ErrorCodeConstant.SUCCESS
                    || result.getData() == null || result.getData().isEmpty()) {
                return null;
            }
            String lowerAnswer = answer.toLowerCase(Locale.ROOT);
            List<String> matched = new ArrayList<>();
            int used = 0;
            for (KnowledgePointDTO point : result.getData()) {
                String name = point.getName();
                if (!StringUtils.hasText(name) || name.length() < 2) {
                    continue;
                }
                if (lowerAnswer.contains(name.toLowerCase(Locale.ROOT))) {
                    String candidate = name.length() > KNOWLEDGE_POINTS_MAX_LENGTH
                            ? name.substring(0, KNOWLEDGE_POINTS_MAX_LENGTH) : name;
                    if (used + candidate.length() + 1 > KNOWLEDGE_POINTS_MAX_LENGTH) {
                        break;
                    }
                    matched.add(candidate);
                    used += candidate.length() + 1;
                }
            }
            return matched.isEmpty() ? null : String.join(",", matched);
        } catch (Exception e) {
            log.warn("知识点归因失败，本轮不落 knowledge_points: chapterId={}, err={}",
                    chapterId, e.getMessage());
            return null;
        }
    }

    private QaHistoryVO toHistoryVO(QaRecord record) {
        QaHistoryVO vo = new QaHistoryVO();
        vo.setId(record.getId());
        vo.setChapterId(record.getChapterId());
        vo.setSessionId(record.getSessionId());
        vo.setRoundNo(record.getRoundNo());
        vo.setQuestion(record.getQuestion());
        vo.setAnswer(record.getAnswer());
        vo.setKnowledgePoints(record.getKnowledgePoints());
        vo.setReferenceText(record.getReferenceText());
        vo.setIsTextbookMatch(record.getIsTextbookMatch());
        vo.setTokensUsed(record.getTokensUsed());
        vo.setResponseTime(record.getResponseTime());
        vo.setCreateTime(record.getCreateTime());
        return vo;
    }
}
