package com.amlve.teach.service.impl;

import com.amlve.common.constant.ErrorMessageConstant;
import com.amlve.common.exception.BusinessException;
import com.amlve.common.utils.SecurityUtils;
import com.amlve.teach.dto.response.PptDownloadData;
import com.amlve.teach.mapper.TeachPptMapper;
import com.amlve.teach.mapper.TeachPptTemplateMapper;
import com.amlve.teach.mapper.TeachPrepareRecordMapper;
import com.amlve.teach.ppt.DeckPipeline;
import com.amlve.teach.ppt.PreviewCache;
import com.amlve.teach.ppt.RenderResult;
import com.amlve.teach.ppt.model.SlideDeck;
import com.amlve.teach.service.PptService;
import com.amlve.teach.tableEnt.TeachPpt;
import com.amlve.teach.tableEnt.TeachPptTemplate;
import com.amlve.teach.tableEnt.TeachPrepareRecord;
import com.amlve.teach.util.PptAvailabilityUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 备课成果 PPT 业务实现。
 * <p>
 * 归属校验：teach_ppt 表无 teacher_id 列，归属校验经 teach_prepare_record（teacher_id + pptx_url）实现，
 * 即只能下载本人备课记录关联的 PPT。
 * <p>
 * 下载计数：成功读取文件后按 file_path 匹配原子自增，防并发丢失。
 * <p>
 * 文件补生成：IR 是唯一内容源，「解析 → 原生渲染 → 落文件记录」。文件失败不影响 IR 与预览，
 * 下载下次重试渲染。接口签名、返回结构、错误语义均不变。
 */
@Slf4j
@Service
public class PptServiceImpl implements PptService {

    /** 补生成互斥锁（按备课记录ID）：避免前端重试/双击并发跑出多份文件与多条 teach_ppt 记录 */
    private final ConcurrentHashMap<Long, Object> regenerateLocks = new ConcurrentHashMap<>();

    @Resource
    private TeachPrepareRecordMapper teachPrepareRecordMapper;

    @Resource
    private TeachPptMapper teachPptMapper;

    @Resource
    private TeachPptTemplateMapper teachPptTemplateMapper;

    @Resource
    private DeckPipeline deckPipeline;

    @Resource
    private PptTxService pptTxService;

    @Resource
    private PreviewCache previewCache;

    @Override
    public PptDownloadData downloadPpt(Long recordId) {
        // 1. 经备课记录校验归属（teach_ppt 无 teacher_id 列）
        TeachPrepareRecord record = teachPrepareRecordMapper.selectById(recordId);
        if (record == null || !SecurityUtils.getUserId().equals(record.getTeacherId())) {
            throw new BusinessException(ErrorMessageConstant.PREPARE_RECORD_NOT_FOUND);
        }

        // 2. 取文件路径：缺失（从未生成 / 被清理）时补生成，补不出来再按原语义报错
        String filePath = record.getPptxUrl();
        if (!isUsableFile(filePath)) {
            filePath = regeneratePptx(record);
            if (filePath == null) {
                // 与改造前完全一致的前端错误语义：有 URL 但文件没了=过期；压根没 URL=还没生成
                throw new BusinessException(StringUtils.hasText(record.getPptxUrl())
                        ? ErrorMessageConstant.PPT_FILE_EXPIRED
                        : ErrorMessageConstant.PREPARE_PPT_NOT_GENERATED);
            }
        }

        // 3. 读取文件内容
        byte[] content;
        try {
            content = Files.readAllBytes(Paths.get(filePath));
        } catch (IOException e) {
            log.error("PPT文件读取失败: recordId={}, path={}", recordId, filePath, e);
            throw new BusinessException(ErrorMessageConstant.PPT_FILE_READ_FAILED);
        }

        // 4. 下载计数 +1（按 file_path 精确匹配，原子自增避免并发丢失）
        teachPptMapper.update(null, new LambdaUpdateWrapper<TeachPpt>()
                .eq(TeachPpt::getFilePath, filePath)
                .setSql("download_count = download_count + 1"));

        // 5. 文件名优先取 teach_ppt.file_name，查不到用 recordId 兜底
        TeachPpt ppt = teachPptMapper.selectOne(new LambdaQueryWrapper<TeachPpt>()
                .eq(TeachPpt::getFilePath, filePath)
                .last("LIMIT 1"));
        PptDownloadData data = new PptDownloadData();
        data.setFileName(ppt != null && StringUtils.hasText(ppt.getFileName())
                ? ppt.getFileName() : "课件_" + recordId + ".pptx");
        data.setContent(content);
        log.info("PPT下载成功: recordId={}, teacherId={}, bytes={}", recordId, record.getTeacherId(), content.length);
        return data;
    }

    /** 路径非空且文件确实存在（生成文件可能已被清理）；与列表/详情接口用同一判定 */
    private boolean isUsableFile(String filePath) {
        return PptAvailabilityUtil.isFileReady(filePath);
    }

    /**
     * 按 IR 补生成：slides_json 是唯一内容源，解析 → 原生渲染 → 落文件记录。
     * 同一记录加进程内互斥：并发请求只生成一份，后到的直接复用先到者写好的 URL。
     *
     * @return 可用的 pptx 文件路径；无法补生成时返回 null（IR 仍在，预览可用）
     */
    private String regeneratePptx(TeachPrepareRecord record) {
        if (!StringUtils.hasText(record.getSlidesJson())) {
            return null;
        }
        Long recordId = record.getId();
        Object lock = regenerateLocks.computeIfAbsent(recordId, key -> new Object());
        try {
            synchronized (lock) {
                // 双重检查：并发下另一个请求可能已经把文件补好并回填了
                TeachPrepareRecord latest = teachPrepareRecordMapper.selectById(recordId);
                if (latest != null && isUsableFile(latest.getPptxUrl())) {
                    return latest.getPptxUrl();
                }
                String slidesJson = latest != null && StringUtils.hasText(latest.getSlidesJson())
                        ? latest.getSlidesJson() : record.getSlidesJson();
                String themeCode = latest != null && StringUtils.hasText(latest.getThemeCode())
                        ? latest.getThemeCode() : record.getThemeCode();
                if (!StringUtils.hasText(themeCode)) {
                    themeCode = resolveDefaultThemeCode();
                }
                return writePptxAndRecord(recordId, slidesJson, themeCode);
            }
        } finally {
            regenerateLocks.remove(recordId, lock);
        }
    }

    private String writePptxAndRecord(Long recordId, String slidesJson, String themeCode) {
        SlideDeck deck = deckPipeline.parse(slidesJson, themeCode);
        if (deck == null) {
            return null;
        }
        RenderResult render = deckPipeline.render(deck, themeCode);
        previewCache.evictRecord(recordId);
        if (!render.hasFile()) {
            return null;
        }
        try {
            pptTxService.savePptAndUrl(recordId, render);
        } catch (Exception e) {
            log.error("补生成落库失败，删除本次新文件: recordId={}, path={}", recordId, render.filePath(), e);
            deleteQuietly(render.filePath());
            return null;
        }
        log.info("PPT补生成完成并已回填: recordId={}, pptxUrl={}", recordId, render.filePath());
        return render.filePath();
    }

    /** 系统默认模板的主题编码（与备课未指定模板时的解析口径一致）；查不到返回 null */
    private String resolveDefaultThemeCode() {
        try {
            List<TeachPptTemplate> templates = teachPptTemplateMapper.selectList(
                    new LambdaQueryWrapper<TeachPptTemplate>()
                            .eq(TeachPptTemplate::getIsSystem, 1)
                            .eq(TeachPptTemplate::getIsActive, 1)
                            .orderByAsc(TeachPptTemplate::getSortOrder));
            return templates.isEmpty() ? null : templates.get(0).getThemeCode();
        } catch (Exception e) {
            log.warn("补生成时读取系统默认模板失败，本次按无主题生成: cause={}", e.getMessage());
            return null;
        }
    }

    private void deleteQuietly(String filePath) {
        try {
            Path path = Paths.get(filePath);
            Files.deleteIfExists(path);
        } catch (Exception ignored) {
            // best-effort 清理，失败不影响原 pptx_url
        }
    }
}
