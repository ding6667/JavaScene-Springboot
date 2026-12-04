package com.amlve.teach.service.impl;

import com.amlve.common.constant.ErrorCodeConstant;
import com.amlve.common.constant.ErrorMessageConstant;
import com.amlve.common.exception.BusinessException;
import com.amlve.common.request.Result;
import com.amlve.common.utils.SecurityUtils;
import com.amlve.teach.dto.response.DeckPreviewResponse;
import com.amlve.teach.dto.response.ThemeIssue;
import com.amlve.teach.mapper.TeachPrepareRecordMapper;
import com.amlve.teach.ppt.PreviewCache;
import com.amlve.teach.ppt.layout.AssembledDeck;
import com.amlve.teach.ppt.layout.DeckAssembler;
import com.amlve.teach.ppt.model.DeckCodec;
import com.amlve.teach.ppt.model.SlideDeck;
import com.amlve.teach.ppt.parse.ModelDeckParser;
import com.amlve.teach.ppt.render.PreviewSerializer;
import com.amlve.teach.ppt.theme.PptThemeResolver;
import com.amlve.teach.ppt.theme.ThemeToken;
import com.amlve.teach.service.PptPreviewService;
import com.amlve.teach.tableEnt.TeachPrepareRecord;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * 预览实现：slides_json 存在但文件未产出时也能正常工作（pptStatus=1 也能预览）。
 * 只缓存成功结果，错误不缓存；IR 回填/补生成后由 PptServiceImpl 主动 evict。
 */
@Slf4j
@Service
public class PptPreviewServiceImpl implements PptPreviewService {

    @Resource
    private TeachPrepareRecordMapper teachPrepareRecordMapper;

    @Resource
    private ModelDeckParser modelDeckParser;

    @Resource
    private DeckAssembler deckAssembler;

    @Resource
    private PreviewSerializer previewSerializer;

    @Resource
    private PptThemeResolver pptThemeResolver;

    @Resource
    private PreviewCache previewCache;

    @Override
    public Result<DeckPreviewResponse> preview(Long recordId) {
        TeachPrepareRecord record = teachPrepareRecordMapper.selectById(recordId);
        if (record == null || !SecurityUtils.getUserId().equals(record.getTeacherId())) {
            throw new BusinessException(ErrorMessageConstant.PREPARE_RECORD_NOT_FOUND);
        }
        if (!StringUtils.hasText(record.getSlidesJson())) {
            return Result.error(ErrorCodeConstant.PPT_PREVIEW_UNSUPPORTED,
                    ErrorMessageConstant.PPT_PREVIEW_UNSUPPORTED_MSG);
        }
        String themeCode = StringUtils.hasText(record.getThemeCode())
                ? record.getThemeCode() : pptThemeResolver.defaultThemeCode();
        ThemeToken theme = pptThemeResolver.resolve(themeCode);
        String cacheKey = PreviewCache.key(recordId, themeCode,
                theme.version(), DeckCodec.deckHash(record.getSlidesJson()));
        DeckPreviewResponse cached = previewCache.get(cacheKey);
        if (cached != null) {
            return Result.success(cached);
        }
        try {
            SlideDeck deck = modelDeckParser.parse(record.getSlidesJson(), themeCode);
            AssembledDeck assembled = deckAssembler.assemble(deck, theme);
            List<ThemeIssue> warnings = new ArrayList<>();
            DeckPreviewResponse response = previewSerializer.serialize(assembled, theme, themeCode, warnings);
            previewCache.put(cacheKey, response);
            return Result.success(response);
        } catch (Exception e) {
            log.error("预览 DrawOp 构建失败: recordId={}", recordId, e);
            return Result.error(ErrorCodeConstant.PPT_PREVIEW_BUILD_FAILED,
                    ErrorMessageConstant.PPT_PREVIEW_BUILD_FAILED_MSG);
        }
    }
}
