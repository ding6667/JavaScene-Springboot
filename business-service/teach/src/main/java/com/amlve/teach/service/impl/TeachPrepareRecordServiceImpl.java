package com.amlve.teach.service.impl;

import com.amlve.common.constant.ErrorMessageConstant;
import com.amlve.common.exception.BusinessException;
import com.amlve.common.request.Result;
import com.amlve.common.utils.FileFormatUtil;
import com.amlve.common.utils.SecurityUtils;
import com.amlve.knowledgeapi.dto.response.ChapterNameDTO;
import com.amlve.knowledgeapi.service.KnowledgeChapterApi;
import com.amlve.teach.dto.response.LessonPlanExportData;
import com.amlve.teach.dto.response.PrepareRecordDetailResponse;
import com.amlve.teach.dto.response.PrepareRecordListResponse;
import com.amlve.teach.enums.PrepareRecordStatusEnum;
import com.amlve.teach.mapper.TeachPrepareRecordMapper;
import com.amlve.teach.ppt.theme.PptThemeResolver;
import com.amlve.teach.ppt.theme.ThemeTokenParser;
import com.amlve.teach.service.TeachPrepareRecordService;
import com.amlve.teach.tableEnt.TeachPrepareRecord;
import com.amlve.teach.util.PptAvailabilityUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 备课记录查询与教案导出业务实现。
 * <p>
 * 归属校验：所有查询强制 teacher_id = 当前登录教师，越权访问抛业务异常。
 * 教案导出：Markdown 经 common 的 FileFormatUtil（python 脚本）转 Word，
 * 导出文件同时落盘留档（失败仅告警不阻断）。
 */
@Slf4j
@Service
public class TeachPrepareRecordServiceImpl implements TeachPrepareRecordService {

    @Resource
    private TeachPrepareRecordMapper teachPrepareRecordMapper;

    @Resource
    private FileFormatUtil fileFormatUtil;

    @Resource
    private KnowledgeChapterApi knowledgeChapterApi;

    @Resource
    private PptThemeResolver pptThemeResolver;

    private static final ObjectMapper PREVIEW_MAPPER = new ObjectMapper();

    /** 生成文件存储根目录（与 PPT 渲染输出目录保持一致） */
    @Resource
    private com.amlve.teach.config.TempProperties tempProperties;

    @Override
    public PrepareRecordListResponse listMyRecords(Long chapterId, Integer pageNum, Integer pageSize) {
        Long teacherId = SecurityUtils.getUserId();
        // 分页查询本人成功记录（生成中/失败记录不入列表），可选按章节过滤，按备课时间倒序
        Page<TeachPrepareRecord> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<TeachPrepareRecord> wrapper = new LambdaQueryWrapper<TeachPrepareRecord>()
                .eq(TeachPrepareRecord::getTeacherId, teacherId)
                .eq(TeachPrepareRecord::getStatus, PrepareRecordStatusEnum.SUCCESS.getCode())
                .eq(chapterId != null, TeachPrepareRecord::getChapterId, chapterId)
                .orderByDesc(TeachPrepareRecord::getCreateTime);
        // slides_json 是长文本 IR，列表不读取；previewAvailable 由 SQL 侧派生
        wrapper.select(TeachPrepareRecord.class, f -> !"slides_json".equals(f.getColumn()));
        Page<TeachPrepareRecord> result = teachPrepareRecordMapper.selectPage(page, wrapper);

        List<Long> ids = result.getRecords().stream().map(TeachPrepareRecord::getId).toList();
        Set<Long> previewable = ids.isEmpty() ? Set.of()
                : new HashSet<>(teachPrepareRecordMapper.selectPreviewableIds(ids));

        PrepareRecordListResponse response = new PrepareRecordListResponse();
        response.setTotal(result.getTotal());
        response.setPageNum(result.getCurrent());
        response.setPageSize(result.getSize());
        response.setRecords(result.getRecords().stream()
                .map(record -> toListItem(record, previewable.contains(record.getId())))
                .collect(Collectors.toList()));
        return response;
    }

    /**
     * 列表项转换：仅携带是否有值标记，不含材料全文。
     * PPT 按三态判定：IR 是否就绪 + 文件是否可读。
     */
    private PrepareRecordListResponse.Item toListItem(TeachPrepareRecord record, boolean previewAvailable) {
        PrepareRecordListResponse.Item item = new PrepareRecordListResponse.Item();
        item.setId(record.getId());
        item.setChapterId(record.getChapterId());
        item.setCreateTime(record.getCreateTime());
        item.setHasLessonPlan(StringUtils.hasText(record.getLessonPlan()));
        item.setHasKeyPoints(StringUtils.hasText(record.getKeyPoints()));
        item.setHasHomework(StringUtils.hasText(record.getHomework()));
        item.setHasLab(StringUtils.hasText(record.getLab()));
        int pptStatus = PptAvailabilityUtil.resolve(previewAvailable, record.getPptxUrl());
        item.setPptStatus(pptStatus);
        item.setHasPpt(pptStatus == PptAvailabilityUtil.STATUS_READY);
        item.setSlideCount(record.getSlideCount());
        item.setPreviewAvailable(previewAvailable);
        return item;
    }

    @Override
    public PrepareRecordDetailResponse getRecordDetail(Long recordId) {
        TeachPrepareRecord record = requireOwnedRecord(recordId);

        PrepareRecordDetailResponse response = new PrepareRecordDetailResponse();
        response.setId(record.getId());
        response.setChapterId(record.getChapterId());
        response.setLessonPlan(record.getLessonPlan());
        response.setKeyPoints(record.getKeyPoints());
        response.setHomework(record.getHomework());
        response.setLab(record.getLab());
        // PPT 三态与列表口径一致：文件未产出时 pptxUrl 返回 null，避免把会 404 的死链给前端
        boolean hasIr = StringUtils.hasText(record.getSlidesJson());
        int pptStatus = PptAvailabilityUtil.resolve(hasIr, record.getPptxUrl());
        response.setPptStatus(pptStatus);
        response.setPptxUrl(pptStatus == PptAvailabilityUtil.STATUS_READY ? record.getPptxUrl() : null);
        // templateId 待 teach_ppt / teach_prepare_record 增加 template_id 列后落库，当前降级返回 null
        response.setTemplateId(null);
        response.setStatus(record.getStatus());
        response.setStatusDesc(PrepareRecordStatusEnum.nameOf(record.getStatus()));
        response.setErrorMsg(record.getErrorMsg());
        response.setCreateTime(record.getCreateTime());
        response.setSlideCount(record.getSlideCount());
        String themeCode = StringUtils.hasText(record.getThemeCode())
                ? record.getThemeCode() : pptThemeResolver.defaultThemeCode();
        response.setThemeCode(themeCode);
        response.setThemeTokens(PREVIEW_MAPPER.convertValue(
                ThemeTokenParser.toJsonNode(pptThemeResolver.resolve(themeCode)), Map.class));
        response.setPreviewAvailable(hasIr);
        return response;
    }

    @Override
    public Integer getRecordStatus(Long recordId) {
        Integer status = teachPrepareRecordMapper.selectStatusByIdAndTeacher(recordId, SecurityUtils.getUserId());
        if (status == null) {
            throw new BusinessException(ErrorMessageConstant.PREPARE_RECORD_NOT_FOUND);
        }
        return status;
    }

    @Override
    public LessonPlanExportData exportLessonPlan(Long recordId) {
        TeachPrepareRecord record = requireOwnedRecord(recordId);
        if (!StringUtils.hasText(record.getLessonPlan())) {
            throw new BusinessException(ErrorMessageConstant.PREPARE_LESSON_PLAN_EMPTY);
        }

        // Markdown 转 Word 字节（common 的 FileFormatUtil，依赖 python 脚本执行环境）
        byte[] wordBytes = fileFormatUtil.generateWord(record.getLessonPlan());

        // 落盘留档 {temp.commonFile}/{yyyy}/{MM}/{dd}/{UUID}.docx，失败不影响导出
        try {
            String dateDir = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy/MM/dd"));
            Path outputDir = Paths.get(tempProperties.getCommonFile(), dateDir);
            Files.createDirectories(outputDir);
            Files.write(Paths.get(outputDir.toString(), UUID.randomUUID() + ".docx"), wordBytes);
        } catch (Exception e) {
            log.warn("教案留档写入失败，不影响本次导出: recordId={}", recordId, e);
        }

        LessonPlanExportData data = new LessonPlanExportData();
        data.setFileName(buildLessonPlanFileName(record));
        data.setContent(wordBytes);
        log.info("教案导出成功: recordId={}, teacherId={}, bytes={}", recordId, record.getTeacherId(), wordBytes.length);
        return data;
    }

    /**
     * 教案导出文件名：{章节名}_教案.docx（章节名取 knowledge-api 短名），
     * 章节查询失败或名为空时降级为 备课教案_{recordId}.docx；非法文件名字符统一替换为下划线
     */
    private String buildLessonPlanFileName(TeachPrepareRecord record) {
        String fallback = "备课教案_" + record.getId() + ".docx";
        try {
            Result<ChapterNameDTO> result = knowledgeChapterApi.getChapterNameById(record.getChapterId());
            if (result == null || result.getCode() != 200 || result.getData() == null) {
                return fallback;
            }
            String name = result.getData().getShortName();
            if (!StringUtils.hasText(name)) {
                name = result.getData().getChapterName();
            }
            if (!StringUtils.hasText(name)) {
                return fallback;
            }
            String safe = name.replaceAll("[\\\\/:*?\"<>|\\s]", "_").trim();
            return safe + "_教案.docx";
        } catch (Exception e) {
            log.warn("教案文件名章节查询异常，降级保底: recordId={}, err={}", record.getId(), e.getMessage());
            return fallback;
        }
    }

    /**
     * 查询并校验备课记录归属：仅本人记录可访问
     */
    private TeachPrepareRecord requireOwnedRecord(Long recordId) {
        TeachPrepareRecord record = teachPrepareRecordMapper.selectById(recordId);
        if (record == null || !SecurityUtils.getUserId().equals(record.getTeacherId())) {
            throw new BusinessException(ErrorMessageConstant.PREPARE_RECORD_NOT_FOUND);
        }
        return record;
    }
}
