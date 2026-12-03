package com.amlve.teach.service.impl;

import com.amlve.agentprepareapi.dto.request.PrepareGenerateRequest;
import com.amlve.agentprepareapi.dto.request.PrepareRequest;
import com.amlve.agentprepareapi.dto.request.TeachingMaterialDTO;
import com.amlve.agentprepareapi.dto.response.PrepareResponse;
import com.amlve.agentprepareapi.service.PrepareAgentClient;
import com.amlve.common.constant.ErrorCodeConstant;
import com.amlve.common.exception.BusinessException;
import com.amlve.common.request.Result;
import com.amlve.teach.enums.PrepareRecordStatusEnum;
import com.amlve.teach.mapper.TeachPptMapper;
import com.amlve.teach.mapper.TeachPrepareRecordMapper;
import com.amlve.teach.ppt.DeckPipeline;
import com.amlve.teach.ppt.DeckResult;
import com.amlve.teach.ppt.layout.DeckAssembler;
import com.amlve.teach.ppt.model.DeckCodec;
import com.amlve.teach.ppt.model.SlideDeck;
import com.amlve.teach.ppt.theme.PptThemeResolver;
import com.amlve.teach.service.TeachPrepareAsyncService;
import com.amlve.teach.tableEnt.TeachPpt;
import com.amlve.teach.tableEnt.TeachPrepareRecord;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 备课材料后台生成实现（运行在 prepareExecutor 虚拟线程上）。
 * <p>
 * 链路顺序：调用智能体拿五类材料 → slides 解析为 IR 并渲染 pptx → 落 teach_ppt 文件记录 →
 * 材料与 pptxUrl 连同 status=1 一次性回写备课记录。PPT 任一环节失败都不会把记录标成成功。
 * <p>
 * 异常无法向外回传，故统一记录日志并把备课记录置为 status=0 + error_msg，
 * 保证每条受理成功的记录最终都能走到终态。远程调用与文件渲染不置于事务内。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TeachPrepareAsyncServiceImpl implements TeachPrepareAsyncService {

    /** 错误信息落库截断长度 */
    private static final int ERROR_MSG_MAX = 500;

    private static final ObjectMapper SLIDES_MAPPER = new ObjectMapper();

    private final PrepareAgentClient prepareAgentClient;

    private final DeckPipeline deckPipeline;

    private final DeckAssembler deckAssembler;

    private final PptThemeResolver pptThemeResolver;

    private final com.amlve.teach.config.TeachPptProperties pptProperties;

    private final TeachPrepareRecordMapper teachPrepareRecordMapper;

    private final TeachPptMapper teachPptMapper;

    @Async("prepareExecutor")
    @Override
    public void generateAsync(Long recordId, Long chapterId, Long teacherId,
                              PrepareRequest agentRequest, TeachingMaterialDTO material, String themeCode) {
        try {
            doGenerate(recordId, chapterId, teacherId, agentRequest, material, themeCode);
        } catch (Exception e) {
            log.error("备课后台生成失败: recordId={}, chapterId={}, teacherId={}",
                    recordId, chapterId, teacherId, e);
            markFailed(recordId, e.getMessage());
        }
    }

    private void doGenerate(Long recordId, Long chapterId, Long teacherId,
                            PrepareRequest agentRequest, TeachingMaterialDTO material, String themeCode) {
        // 1. 调用备课智能体（一次工作流返回五类材料）；页数不达标回炉重造，失败即中断
        PrepareResponse agentResult = generateWithPageCheck(recordId, agentRequest, material, themeCode);

        // 2. PPT 门面：slides → IR → OOXML 原生渲染。IR 解析成功即有 slideCount，文件失败不阻断其余材料回写
        String pptxUrl = null;
        SlideDeck deck = null;
        String deckJson = null;
        Integer slideCount = null;
        if (agentResult.getSlides() != null && !agentResult.getSlides().isBlank()) {
            DeckResult result = deckPipeline.build(agentResult.getSlides(), themeCode);
            deck = result.deck();
            deckJson = deck == null ? null : DeckCodec.toJson(deck);
            pptxUrl = result.render().filePath();
            slideCount = deck == null ? null : result.render().slideCount();
            if (pptxUrl == null) {
                log.warn("PPT 文件未产出（{}），本次仅回写其余备课材料: recordId={}, chapterId={}",
                        result.render().status(), recordId, chapterId);
            }
        }

        // 3. PPT 文件记录落库（仅生成了文件才落；先落记录再翻状态，下载接口按 file_path 匹配）
        if (pptxUrl != null) {
            TeachPpt ppt = new TeachPpt();
            ppt.setRecordId(recordId);
            ppt.setFileName(Paths.get(pptxUrl).getFileName().toString());
            ppt.setFilePath(pptxUrl);
            ppt.setDownloadCount(0);
            teachPptMapper.insert(ppt);
        }

        // 4. 材料、IR、pptxUrl、theme_code 与 status=1 在同一条 UPDATE 里落地，避免半态
        TeachPrepareRecord update = new TeachPrepareRecord();
        update.setId(recordId);
        update.setLessonPlan(agentResult.getLessonPlan());
        update.setKeyPoints(agentResult.getKeyPoints());
        update.setHomework(agentResult.getHomework());
        update.setLab(agentResult.getLab());
        update.setSlidesJson(deckJson);
        update.setSlideCount(slideCount);
        update.setPptxUrl(pptxUrl);
        update.setThemeCode(themeCode);
        update.setStatus(PrepareRecordStatusEnum.SUCCESS.getCode());
        teachPrepareRecordMapper.updateById(update);

        log.info("备课后台生成成功: recordId={}, chapterId={}, teacherId={}, themeCode={}, pptxUrl={}, slideCount={}",
                recordId, chapterId, teacherId, themeCode, pptxUrl, slideCount);
    }

    /**
     * 调用智能体并做页数校验：开启 pptx 且配置了 pageRange 时，按最终渲染页数（含版式拆页）校验；
     * 不达标把差异回填到 userMessage 回炉重造，首轮 + 最多 3 次回炉仍不达标则整条记录失败。
     */
    private PrepareResponse generateWithPageCheck(Long recordId, PrepareRequest agentRequest,
                                                  TeachingMaterialDTO material, String themeCode) {
        boolean pptxOn = "1".equals(agentRequest.getPptx());
        int[] range = pptxOn && agentRequest.getPptConfig() != null
                ? parsePageRange(agentRequest.getPptConfig().getPageRange()) : null;
        int maxAttempts = maxAttempts();
        String originalUserMessage = agentRequest.getUserMessage();
        String feedback = null;
        for (int attempt = 1; ; attempt++) {
            if (feedback != null) {
                agentRequest.setUserMessage(originalUserMessage == null || originalUserMessage.isBlank()
                        ? feedback : originalUserMessage + "\n\n" + feedback);
            }
            Result<PrepareResponse> raw = prepareAgentClient.generate(
                    new PrepareGenerateRequest(agentRequest, material));
            if (raw == null || raw.getCode() != ErrorCodeConstant.SUCCESS) {
                throw new BusinessException("备课智能体调用失败: "
                        + (raw == null ? "接口返回为空" : raw.getMessage()));
            }
            PrepareResponse result = raw.getData();
            if (range == null) {
                return result;
            }
            int slidesCount = countSlides(result.getSlides());
            int pages = countRenderedPages(result.getSlides(), themeCode);
            if (slidesCount > 0 && pages >= range[0] && pages <= range[1]) {
                if (attempt > 1) {
                    log.info("备课页数校验通过: recordId={}, 第 {} 次生成, slides={}, pages={}",
                            recordId, attempt, slidesCount, pages);
                }
                return result;
            }
            if (attempt >= maxAttempts) {
                throw new BusinessException("页数校验未通过: 要求 " + range[0] + "-" + range[1]
                        + " 页, 已回炉 " + (maxAttempts - 1) + " 次, 最后实际 "
                        + (slidesCount == 0 ? "无有效 slides"
                        : pages + " 页（slides " + slidesCount + " 页）"));
            }
            feedback = buildPageFeedback(range, slidesCount, pages, attempt, maxAttempts);
            log.warn("备课页数不达标，回炉重造: recordId={}, 第 {} 次, slides={}, pages={}, 要求={}-{}",
                    recordId, attempt, slidesCount, pages, range[0], range[1]);
        }
    }

    /** 页数校验最大生成次数（Nacos teach.ppt.generation.max-attempts 热更新），最小 1 */
    private int maxAttempts() {
        return Math.max(1, pptProperties.getGeneration().getMaxAttempts());
    }

    /** 回炉反馈：说明上次页数与目标，给出 slides 数量建议（最终渲染会比 slides 多，按差额折算） */
    private String buildPageFeedback(int[] range, int slidesCount, int pages, int attempt, int maxAttempts) {
        String attemptInfo = "（这是第 " + attempt + " 次生成，最多 " + maxAttempts + " 次）";
        if (slidesCount <= 0) {
            return "【页数校验未通过】" + attemptInfo + "上一次没有返回有效的 slides 数组。请重新生成完整课件，"
                    + "最终页数必须落入 " + range[0] + "-" + range[1] + " 页。";
        }
        if (pages <= 0) {
            return "【页数校验未通过】" + attemptInfo + "上一次返回的 slides 无法解析为有效课件。请重新生成合法的 slides JSON，"
                    + "最终页数必须落入 " + range[0] + "-" + range[1] + " 页。";
        }
        int target = slidesCount + (pages < range[0] ? range[0] - pages : range[1] - pages);
        target = Math.max(target, Math.max(1, range[0] - 2));
        return "【页数校验未通过】" + attemptInfo + "上一次输出 slides " + slidesCount + " 页，最终渲染 " + pages
                + " 页，要求 " + range[0] + "-" + range[1] + " 页。请重新生成完整课件：不得删减知识点，"
                + "把 slides 数量调整到约 " + target + " 页，使最终页数落入要求范围。";
    }

    /** pageRange 解析："20-22" → {20, 22}；缺失或无法解析返回 null（不校验） */
    private int[] parsePageRange(String pageRange) {
        if (pageRange == null || pageRange.isBlank()) {
            return null;
        }
        Matcher matcher = Pattern.compile("\\d+").matcher(pageRange);
        List<Integer> nums = new ArrayList<>();
        while (matcher.find() && nums.size() < 2) {
            nums.add(Integer.parseInt(matcher.group()));
        }
        if (nums.isEmpty()) {
            return null;
        }
        int lo = nums.get(0);
        int hi = nums.size() > 1 ? nums.get(1) : lo;
        if (hi < lo) {
            int tmp = lo;
            lo = hi;
            hi = tmp;
        }
        return new int[]{Math.max(lo, 1), Math.max(hi, 1)};
    }

    /** 按最终渲染页数计数（含版式自动拆页），与预览/下载口径一致 */
    private int countRenderedPages(String slidesJson, String themeCode) {
        SlideDeck deck = deckPipeline.parse(slidesJson, themeCode);
        if (deck == null) {
            return 0;
        }
        String code = StringUtils.hasText(themeCode) ? themeCode : pptThemeResolver.defaultThemeCode();
        return deckAssembler.assemble(deck, pptThemeResolver.resolve(code)).pages().size();
    }

    /** slides JSON 数组长度；非法内容返回 0 */
    private int countSlides(String slidesJson) {
        if (slidesJson == null || slidesJson.isBlank()) {
            return 0;
        }
        try {
            JsonNode root = SLIDES_MAPPER.readTree(slidesJson);
            return root.isArray() ? root.size() : 0;
        } catch (Exception e) {
            return 0;
        }
    }

    /** 备课记录置为失败终态（status=0，错误信息截断），回写自身失败只记日志 */
    private void markFailed(Long recordId, String errorMsg) {
        try {
            TeachPrepareRecord update = new TeachPrepareRecord();
            update.setId(recordId);
            update.setStatus(PrepareRecordStatusEnum.FAILED.getCode());
            update.setErrorMsg(errorMsg == null ? null
                    : errorMsg.substring(0, Math.min(errorMsg.length(), ERROR_MSG_MAX)));
            teachPrepareRecordMapper.updateById(update);
        } catch (Exception ex) {
            log.error("备课失败状态回写异常: recordId={}", recordId, ex);
        }
    }
}
