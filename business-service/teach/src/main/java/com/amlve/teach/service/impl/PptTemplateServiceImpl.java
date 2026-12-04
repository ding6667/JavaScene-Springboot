package com.amlve.teach.service.impl;

import com.amlve.common.constant.ErrorMessageConstant;
import cn.hutool.core.bean.BeanUtil;
import com.amlve.common.exception.BusinessException;
import com.amlve.common.utils.SecurityUtils;
import com.amlve.teach.dto.request.PptTemplateSaveRequest;
import com.amlve.teach.dto.response.PptTemplateDetailVO;
import com.amlve.teach.dto.response.PptTemplateResponse;
import com.amlve.teach.dto.response.ThemeBriefResponse;
import com.amlve.teach.dto.response.ThemeDetailResponse;
import com.amlve.teach.mapper.TeachPptTemplateMapper;
import com.amlve.teach.mapper.TeachPptThemeMapper;
import com.amlve.teach.dto.response.ThemeIssue;
import com.amlve.teach.ppt.SampleDeck;
import com.amlve.teach.ppt.layout.AssembledDeck;
import com.amlve.teach.ppt.model.DeckCodec;
import com.amlve.teach.ppt.model.SlideDeck;
import com.amlve.teach.ppt.layout.DeckAssembler;
import com.amlve.teach.ppt.render.PreviewSerializer;
import com.amlve.teach.ppt.theme.PptThemeResolver;
import com.amlve.teach.ppt.theme.ThemeToken;
import com.amlve.teach.ppt.theme.ThemeTokenParser;
import com.amlve.teach.dto.response.DeckPreviewResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.amlve.teach.service.PptTemplateService;
import com.amlve.teach.tableEnt.TeachPptTemplate;
import com.amlve.teach.tableEnt.TeachPptTheme;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * PPT 模板管理业务实现。
 * <p>
 * 模板可见范围：is_system=1 的系统模板对所有教师开放；
 * 自定义模板仅归属人可见、可改，系统模板一律禁止修改。
 */
@Slf4j
@Service
public class PptTemplateServiceImpl implements PptTemplateService {

    @Resource
    private TeachPptTemplateMapper teachPptTemplateMapper;
    @Resource
    private TeachPptThemeMapper teachPptThemeMapper;
    @Resource
    private PptThemeResolver pptThemeResolver;
    @Resource
    private DeckAssembler deckAssembler;
    @Resource
    private PreviewSerializer previewSerializer;

    private static final ObjectMapper THEME_MAPPER = new ObjectMapper();

    @Override
    public List<PptTemplateResponse> listTemplates() {
        Long teacherId = SecurityUtils.getUserId();
        // 条件：is_active=1 AND (is_system=1 OR teacher_id=当前用户)，按 sort_order 升序
        List<TeachPptTemplate> templates = teachPptTemplateMapper.selectList(
                new LambdaQueryWrapper<TeachPptTemplate>()
                        .eq(TeachPptTemplate::getIsActive, 1)
                        .and(w -> w.eq(TeachPptTemplate::getIsSystem, 1)
                                .or().eq(TeachPptTemplate::getTeacherId, teacherId))
                        .orderByAsc(TeachPptTemplate::getSortOrder));
        return templates.stream().map(this::toListItem).collect(Collectors.toList());
    }

    /** 列表项转换：不含 structure_md 全文 */
    private PptTemplateResponse toListItem(TeachPptTemplate template) {
        PptTemplateResponse response = new PptTemplateResponse();
        response.setId(template.getId());
        response.setName(template.getName());
        response.setDescription(template.getDescription());
        response.setThemeCode(template.getThemeCode());
        response.setIsSystem(template.getIsSystem());
        response.setSortOrder(template.getSortOrder());
        return response;
    }

    @Override
    public PptTemplateDetailVO getTemplateDetail(Long templateId) {
        TeachPptTemplate template = teachPptTemplateMapper.selectById(templateId);
        if (template == null) {
            throw new BusinessException(ErrorMessageConstant.TEMPLATE_NOT_FOUND);
        }
        // 自定义模板仅归属人可查；系统模板所有教师可查
        if (template.getIsSystem() == null || template.getIsSystem() != 1) {
            if (!SecurityUtils.getUserId().equals(template.getTeacherId())) {
                throw new BusinessException(ErrorMessageConstant.TEMPLATE_NOT_FOUND);
            }
        }

        PptTemplateDetailVO vo = new PptTemplateDetailVO();
        vo.setId(template.getId());
        vo.setName(template.getName());
        vo.setDescription(template.getDescription());
        vo.setThemeCode(template.getThemeCode());
        vo.setStructureMd(template.getStructureMd());
        vo.setStructureJson(template.getStructureJson());
        vo.setIsSystem(template.getIsSystem());
        vo.setTeacherId(template.getTeacherId());
        vo.setSortOrder(template.getSortOrder());
        return vo;
    }

    @Override
    public Long saveTemplate(PptTemplateSaveRequest request) {
        if (request.getId() == null) {
            return insertTemplate(request);
        }
        return updateTemplate(request);
    }

    /** 新增自定义模板：is_system=0、归属当前教师、默认启用 */
    private Long insertTemplate(PptTemplateSaveRequest request) {
        requireActiveTheme(request.getThemeCode(), SecurityUtils.getUserId());
        TeachPptTemplate template = new TeachPptTemplate();
        template.setName(request.getName());
        template.setDescription(request.getDescription());
        template.setThemeCode(request.getThemeCode());
        template.setStructureMd(request.getStructureMd());
        template.setStructureJson(request.getStructureJson());
        template.setIsSystem(0);
        template.setTeacherId(SecurityUtils.getUserId());
        template.setIsActive(1);
        // 自定义模板排序值为 0（系统模板 1 起），列表中排在系统模板之前
        template.setSortOrder(0);
        teachPptTemplateMapper.insert(template);
        log.info("新增自定义PPT模板: templateId={}, teacherId={}, name={}",
                template.getId(), template.getTeacherId(), template.getName());
        return template.getId();
    }

    /** 修改自定义模板：系统模板拒绝、他人模板拒绝 */
    private Long updateTemplate(PptTemplateSaveRequest request) {
        TeachPptTemplate template = teachPptTemplateMapper.selectById(request.getId());
        if (template == null) {
            throw new BusinessException(ErrorMessageConstant.TEMPLATE_NOT_FOUND);
        }
        if (template.getIsSystem() != null && template.getIsSystem() == 1) {
            throw new BusinessException(ErrorMessageConstant.TEMPLATE_SYSTEM_READONLY);
        }
        if (!SecurityUtils.getUserId().equals(template.getTeacherId())) {
            throw new BusinessException(ErrorMessageConstant.TEMPLATE_NOT_FOUND);
        }
        requireActiveTheme(request.getThemeCode(), SecurityUtils.getUserId());

        template.setName(request.getName());
        template.setDescription(request.getDescription());
        template.setThemeCode(request.getThemeCode());
        template.setStructureMd(request.getStructureMd());
        template.setStructureJson(request.getStructureJson());
        teachPptTemplateMapper.updateById(template);
        log.info("修改自定义PPT模板: templateId={}, teacherId={}", template.getId(), template.getTeacherId());
        return template.getId();
    }

    /**
     * 模板保存前校验主题：启用 + 可见（系统主题所有人可用，自定义主题仅归属人）。
     * 主题由 teach_ppt_theme 管理，新增主题无需改代码；不满足时沿用 THEME_NOT_FOUND，不暴露他人主题是否存在。
     */
    private void requireActiveTheme(String themeCode, Long teacherId) {
        Long count = teachPptThemeMapper.selectCount(new LambdaQueryWrapper<TeachPptTheme>()
                .eq(TeachPptTheme::getThemeCode, themeCode)
                .eq(TeachPptTheme::getIsActive, 1)
                .and(w -> w.eq(TeachPptTheme::getIsCustom, 0)
                        .or().eq(TeachPptTheme::getTeacherId, teacherId)));
        if (count == null || count == 0) {
            throw new BusinessException(ErrorMessageConstant.THEME_NOT_FOUND);
        }
    }

    @Override
    public List<ThemeBriefResponse> listThemes() {
        Long userId = SecurityUtils.getUserId();
        List<TeachPptTheme> themes = teachPptThemeMapper.selectList(new LambdaQueryWrapper<TeachPptTheme>()
                .eq(TeachPptTheme::getIsActive, 1)
                .and(w -> w.eq(TeachPptTheme::getIsCustom, 0)
                        .or().eq(TeachPptTheme::getTeacherId, userId))
                .orderByAsc(TeachPptTheme::getSortOrder));

        return themes.stream().map(t -> toThemeListItem(t, userId)).collect(Collectors.toList());
    }

    @Override
    public ThemeDetailResponse getThemeDetail(String code) {
        TeachPptTheme theme = teachPptThemeMapper.selectOne(new LambdaQueryWrapper<TeachPptTheme>()
                .eq(TeachPptTheme::getThemeCode, code));
        if (theme == null) {
            throw new BusinessException(ErrorMessageConstant.THEME_NOT_FOUND);
        }
        Long userId = SecurityUtils.getUserId();
        boolean custom = theme.getIsCustom() != null && theme.getIsCustom() == 1;
        boolean owned = custom && userId != null && userId.equals(theme.getTeacherId());
        if (custom && !owned) {
            // 自定义主题私有：不暴露他人主题是否存在
            throw new BusinessException(ErrorMessageConstant.THEME_NOT_FOUND);
        }
        ThemeDetailResponse response = BeanUtil.toBean(theme, ThemeDetailResponse.class);
        ThemeToken tokens = pptThemeResolver.resolve(code);
        response.setTokens(THEME_MAPPER.convertValue(ThemeTokenParser.toJsonNode(tokens), Map.class));
        response.setIsCustom(theme.getIsCustom() == null ? 0 : theme.getIsCustom());
        response.setEditable(owned);
        ThemeToken rawToken = ThemeTokenParser.merge(ThemeTokenParser.defaults(),
                ThemeTokenParser.fromJson(theme.getTokenJson()));
        if (rawToken.getBgImage() != null) {
            response.setBgImage(ThemeTokenParser.toJsonNode(rawToken).get("bgImage"));
        }
        // 示例页：有 sample_json 用它，否则用内置 SampleDeck；失败不静默——samplePages 置空并给 sampleError
        try {
            SlideDeck sampleDeck = buildSampleDeck(theme, code);
            AssembledDeck sample = deckAssembler.assemble(sampleDeck, tokens);
            DeckPreviewResponse preview = previewSerializer.serialize(sample, tokens, code, new ArrayList<>());
            response.setSamplePages(preview.getPages());
            response.setAssets(preview.getAssets());
        } catch (Exception e) {
            log.warn("主题示例页渲染失败: themeCode={}, cause={}", code, e.getMessage());
            response.setSamplePages(null);
            response.setSampleError("示例暂不可用");
        }
        return response;
    }

    /** 示例稿件来源：主题 sample_json → 内置 SampleDeck */
    private SlideDeck buildSampleDeck(TeachPptTheme theme, String code) {
        if (theme.getSampleJson() != null && !theme.getSampleJson().isBlank()) {
            try {
                return DeckCodec.readDeck(DeckCodec.readTree(theme.getSampleJson()), code);
            } catch (Exception e) {
                log.warn("主题示例稿件解析失败，回落内置示例: themeCode={}, cause={}", code, e.getMessage());
            }
        }
        return SampleDeck.create(code);
    }

    /** 主题转换：version 字段 Integer → String；补自定义/可编辑/背景图字段 */
    private ThemeBriefResponse toThemeListItem(TeachPptTheme theme, Long userId) {
        ThemeBriefResponse response = BeanUtil.toBean(theme, ThemeBriefResponse.class);
        response.setVersion(theme.getVersion() == null ? "1" : String.valueOf(theme.getVersion()));
        ThemeToken tokens = pptThemeResolver.resolve(theme.getThemeCode());
        response.setSwatch(List.of(tokens.color("bg"), tokens.color("accent"), tokens.color("surface")));
        boolean owned = theme.getIsCustom() != null && theme.getIsCustom() == 1
                && userId != null && userId.equals(theme.getTeacherId());
        response.setIsCustom(theme.getIsCustom() == null ? 0 : theme.getIsCustom());
        response.setEditable(owned);
        ThemeToken raw = ThemeTokenParser.merge(ThemeTokenParser.defaults(),
                ThemeTokenParser.fromJson(theme.getTokenJson()));
        if (raw.getBgImage() != null) {
            response.setBgImage(ThemeTokenParser.toJsonNode(raw).get("bgImage"));
        }
        return response;
    }
}
