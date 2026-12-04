package com.amlve.teach.service.impl;

import com.amlve.common.constant.ErrorCodeConstant;
import com.amlve.common.constant.ErrorMessageConstant;
import com.amlve.common.exception.BusinessException;
import com.amlve.teach.config.TeachPptProperties;
import com.amlve.teach.dto.request.PptTemplatePreviewRequest;
import com.amlve.teach.dto.request.ThemeCopyRequest;
import com.amlve.teach.dto.request.ThemePreviewRequest;
import com.amlve.teach.dto.request.ThemeSaveRequest;
import com.amlve.teach.dto.request.ThemeValidateRequest;
import com.amlve.teach.dto.response.DeckPreviewResponse;
import com.amlve.teach.dto.response.ThemeEditResponse;
import com.amlve.teach.dto.response.ThemeIssue;
import com.amlve.teach.dto.response.ThemeSaveResponse;
import com.amlve.teach.dto.response.ThemeValidateResponse;
import com.amlve.teach.mapper.TeachPptTemplateMapper;
import com.amlve.teach.mapper.TeachPptThemeMapper;
import com.amlve.teach.ppt.PreviewCache;
import com.amlve.teach.ppt.SampleDeck;
import com.amlve.teach.ppt.asset.ThemeAssetService;
import com.amlve.teach.ppt.layout.AssembledDeck;
import com.amlve.teach.ppt.layout.DeckAssembler;
import com.amlve.teach.ppt.model.DeckCodec;
import com.amlve.teach.ppt.model.Slide;
import com.amlve.teach.ppt.model.SlideDeck;
import com.amlve.teach.ppt.parse.SkeletonDeckBuilder;
import com.amlve.teach.ppt.render.PreviewSerializer;
import com.amlve.teach.ppt.theme.PptThemeResolver;
import com.amlve.teach.ppt.theme.ThemeToken;
import com.amlve.teach.ppt.theme.ThemeTokenParser;
import com.amlve.teach.ppt.theme.ThemeTokenValidator;
import com.amlve.teach.service.PptThemeService;
import com.amlve.teach.tableEnt.TeachPptTemplate;
import com.amlve.teach.tableEnt.TeachPptTheme;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 主题自定义核心实现。
 * 约定：写接口只处理自定义主题（系统预置只读）；预览不落库；所有变更 evict 本机缓存。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PptThemeServiceImpl implements PptThemeService {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final int CUSTOM_SORT_ORDER = 100;

    private final TeachPptThemeMapper themeMapper;

    private final TeachPptTemplateMapper templateMapper;

    private final PptThemeResolver themeResolver;

    private final ThemeTokenValidator validator;

    private final ThemeAssetService assetService;

    private final DeckAssembler deckAssembler;

    private final PreviewSerializer previewSerializer;

    private final SkeletonDeckBuilder skeletonDeckBuilder;

    private final PreviewCache previewCache;

    private final TeachPptProperties properties;

    // ==================== 编辑读取 ====================

    @Override
    public ThemeEditResponse getEdit(String themeCode, Long userId) {
        TeachPptTheme theme = requireExisting(themeCode);
        if (!isVisible(theme, userId)) {
            throw new BusinessException(ErrorCodeConstant.PPT_THEME_NOT_EDITABLE,
                    ErrorMessageConstant.PPT_THEME_NOT_EDITABLE_MSG);
        }
        ThemeEditResponse response = new ThemeEditResponse();
        response.setThemeCode(theme.getThemeCode());
        response.setName(theme.getName());
        response.setDescription(theme.getDescription());
        response.setVersion(theme.getVersion());
        response.setIsCustom(theme.getIsCustom());
        response.setEditable(isOwned(theme, userId));
        response.setBaseThemeCode(theme.getBaseThemeCode());
        // 编辑态返回未做 alpha 合成的原始令牌视图（保留 8 位色给编辑器）
        ThemeToken token = ThemeTokenParser.merge(ThemeTokenParser.defaults(),
                ThemeTokenParser.fromJson(theme.getTokenJson()));
        token.setMeta(new ThemeToken.Meta(theme.getName(),
                theme.getVersion() == null ? 1 : theme.getVersion(), theme.getBaseThemeCode()));
        response.setTokens(ThemeTokenParser.toJsonNode(token));
        if (StringUtils.hasText(theme.getSampleJson())) {
            try {
                response.setSampleJson(DeckCodec.readTree(theme.getSampleJson()));
            } catch (Exception e) {
                log.warn("主题示例稿件解析失败: themeCode={}, cause={}", themeCode, e.getMessage());
            }
        }
        if (token.getBgImage() != null) {
            DeckPreviewResponse.AssetRef ref = assetService.describe(token.getBgImage().drawSrc());
            if (ref != null) {
                response.setAssets(List.of(ref));
            }
        }
        if (theme.getUpdateTime() != null) {
            response.setUpdatedAt(theme.getUpdateTime().format(TIME_FORMAT));
        }
        return response;
    }

    // ==================== 保存 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ThemeSaveResponse save(ThemeSaveRequest request, Long userId) {
        ThemeToken partial = ThemeTokenParser.fromJson(request.getTokens());
        ThemeTokenValidator.Result validation = validator.validate(partial, request.getSampleJson());
        if (!validation.valid()) {
            throw new BusinessException(ErrorCodeConstant.PPT_THEME_TOKEN_INVALID, joinIssues(validation.errors()));
        }
        boolean create = !StringUtils.hasText(request.getThemeCode());
        TeachPptTheme entity;
        ThemeToken base;
        if (create) {
            entity = new TeachPptTheme();
            String baseCode = StringUtils.hasText(request.getBaseThemeCode())
                    ? request.getBaseThemeCode() : themeResolver.defaultThemeCode();
            base = resolveVisibleToken(baseCode, userId, new ArrayList<>());
            entity.setThemeCode(generateCode());
            entity.setVersion(1);
            entity.setIsCustom(1);
            entity.setTeacherId(userId);
            entity.setIsActive(1);
            entity.setSortOrder(CUSTOM_SORT_ORDER);
            entity.setBaseThemeCode(baseCode);
            entity.setName(request.getName());
            entity.setDescription(request.getDescription());
        } else {
            entity = requireEditable(request.getThemeCode(), userId);
            if (request.getVersion() == null || !request.getVersion().equals(entity.getVersion())) {
                throw new BusinessException(ErrorCodeConstant.PPT_THEME_VERSION_CONFLICT,
                        ErrorMessageConstant.PPT_THEME_VERSION_CONFLICT_MSG);
            }
            base = resolveVisibleToken(entity.getThemeCode(), userId, new ArrayList<>());
            entity.setVersion(entity.getVersion() + 1);
            entity.setName(request.getName());
            entity.setDescription(request.getDescription());
        }

        ThemeToken merged = ThemeTokenParser.merge(base, partial);
        applyBgImageMetadata(merged);
        merged.setMeta(new ThemeToken.Meta(entity.getName(), entity.getVersion(), entity.getBaseThemeCode()));
        entity.setTokenJson(ThemeTokenParser.toJsonNode(merged).toString());
        entity.setBgImageAssetId(merged.getBgImage() == null ? null : merged.getBgImage().assetId());
        entity.setSampleJson(request.getSampleJson() == null ? null : request.getSampleJson().toString());

        if (create) {
            themeMapper.insert(entity);
        } else {
            themeMapper.updateById(entity);
        }
        evict(entity.getThemeCode());

        ThemeSaveResponse response = new ThemeSaveResponse();
        response.setThemeCode(entity.getThemeCode());
        response.setVersion(entity.getVersion());
        response.setWarnings(validation.warnings());
        log.info("主题保存成功: themeCode={}, version={}, teacherId={}, create={}",
                entity.getThemeCode(), entity.getVersion(), userId, create);
        return response;
    }

    // ==================== 校验 ====================

    @Override
    public ThemeValidateResponse validate(ThemeValidateRequest request) {
        ThemeToken partial = ThemeTokenParser.fromJson(request.getTokens());
        ThemeTokenValidator.Result result = validator.validate(partial, request.getSampleJson());
        ThemeValidateResponse response = new ThemeValidateResponse();
        response.setValid(result.valid());
        response.setErrors(result.errors());
        response.setWarnings(result.warnings());
        response.setTokens(ThemeTokenParser.toJsonNode(result.token()));
        return response;
    }

    // ==================== 实时预览 ====================

    @Override
    public DeckPreviewResponse preview(ThemePreviewRequest request, Long userId) {
        List<ThemeIssue> warnings = new ArrayList<>();
        String baseCode = StringUtils.hasText(request.getThemeCode())
                ? request.getThemeCode()
                : StringUtils.hasText(request.getBaseThemeCode())
                        ? request.getBaseThemeCode() : themeResolver.defaultThemeCode();
        ThemeToken base = resolveVisibleToken(baseCode, userId, warnings);
        ThemeToken partial = ThemeTokenParser.fromJson(request.getTokens());
        ThemeToken merged = ThemeTokenParser.merge(base, partial);

        ThemeTokenValidator.Result validation = validator.validate(partial, request.getSampleJson());
        // 预览：背景图缺失降级为无背景（不阻断），其余错误照常 3004
        List<ThemeIssue> blocking = validation.errors().stream()
                .filter(e -> !"BG_ASSET_MISSING".equals(e.getCode()))
                .collect(Collectors.toList());
        if (!blocking.isEmpty()) {
            throw new BusinessException(ErrorCodeConstant.PPT_THEME_TOKEN_INVALID, joinIssues(blocking));
        }
        if (merged.getBgImage() != null && !assetService.exists(merged.getBgImage().assetId())) {
            merged.setBgImage(null);
            warnings.add(new ThemeIssue("ASSET_MISSING", "bgImage", "背景图不存在，已按底色预览"));
        }
        warnings.addAll(validation.warnings());
        applyBgImageMetadata(merged);

        SlideDeck deck = buildPreviewDeck(request.getSampleJson(), baseCode, request.getMaxPages());
        return assembleAndSerialize(deck, merged, baseCode, warnings);
    }

    // ==================== 复制 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ThemeSaveResponse copy(ThemeCopyRequest request, Long userId) {
        TeachPptTheme source = requireExisting(request.getSourceCode());
        if (!isVisible(source, userId)) {
            throw new BusinessException(ErrorMessageConstant.THEME_NOT_FOUND);
        }
        ThemeToken token = themeResolver.resolve(source.getThemeCode());
        ThemeToken copy = ThemeTokenParser.merge(new ThemeToken(), token);

        TeachPptTheme entity = new TeachPptTheme();
        entity.setThemeCode(generateCode());
        entity.setName(request.getName());
        entity.setDescription(source.getDescription());
        entity.setVersion(1);
        entity.setIsCustom(1);
        entity.setTeacherId(userId);
        entity.setIsActive(1);
        entity.setSortOrder(CUSTOM_SORT_ORDER);
        entity.setBaseThemeCode(source.getThemeCode());
        entity.setBgImageAssetId(copy.getBgImage() == null ? null : copy.getBgImage().assetId());
        entity.setSampleJson(source.getSampleJson());
        copy.setMeta(new ThemeToken.Meta(request.getName(), 1, source.getThemeCode()));
        entity.setTokenJson(ThemeTokenParser.toJsonNode(copy).toString());
        themeMapper.insert(entity);
        evict(entity.getThemeCode());

        ThemeSaveResponse response = new ThemeSaveResponse();
        response.setThemeCode(entity.getThemeCode());
        response.setVersion(1);
        log.info("主题复制成功: source={}, target={}, teacherId={}",
                source.getThemeCode(), entity.getThemeCode(), userId);
        return response;
    }

    // ==================== 停用/启用 ====================

    @Override
    public void updateStatus(String themeCode, boolean active, Long userId) {
        TeachPptTheme entity = requireEditable(themeCode, userId);
        entity.setIsActive(active ? 1 : 0);
        themeMapper.updateById(entity);
        evict(themeCode);
        log.info("主题状态变更: themeCode={}, active={}, teacherId={}", themeCode, active, userId);
    }

    // ==================== 模板骨架预览 ====================

    @Override
    public DeckPreviewResponse previewTemplate(PptTemplatePreviewRequest request, Long userId) {
        List<ThemeIssue> warnings = new ArrayList<>();
        String structureMd = request.getStructureMd();
        if (!StringUtils.hasText(structureMd) && request.getTemplateId() != null) {
            TeachPptTemplate template = templateMapper.selectById(request.getTemplateId());
            if (template == null || !canReadTemplate(template, userId)) {
                throw new BusinessException(ErrorMessageConstant.TEMPLATE_NOT_FOUND);
            }
            structureMd = template.getStructureMd();
        }
        String themeCode = StringUtils.hasText(request.getThemeCode())
                ? request.getThemeCode() : themeResolver.defaultThemeCode();
        ThemeToken base = resolveVisibleToken(themeCode, userId, warnings);
        ThemeToken partial = ThemeTokenParser.fromJson(request.getTokens());
        ThemeToken merged = ThemeTokenParser.merge(base, partial);
        if (merged.getBgImage() != null && !assetService.exists(merged.getBgImage().assetId())) {
            merged.setBgImage(null);
            warnings.add(new ThemeIssue("ASSET_MISSING", "bgImage", "背景图不存在，已按底色预览"));
        }
        applyBgImageMetadata(merged);

        SlideDeck deck = skeletonDeckBuilder.build(structureMd, themeCode);
        return assembleAndSerialize(deck, merged, themeCode, warnings);
    }

    // ==================== 内部 ====================

    private DeckPreviewResponse assembleAndSerialize(SlideDeck deck, ThemeToken token,
                                                     String themeCode, List<ThemeIssue> warnings) {
        try {
            AssembledDeck assembled = deckAssembler.assemble(deck, token);
            return previewSerializer.serialize(assembled, token, themeCode, warnings);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("主题预览渲染失败: themeCode={}", themeCode, e);
            throw new BusinessException(ErrorCodeConstant.PPT_THEME_PREVIEW_FAILED,
                    ErrorMessageConstant.PPT_THEME_PREVIEW_FAILED_MSG);
        }
    }

    /** 示例稿件优先级：请求样例 → 主题已保存样例 → 内置 SampleDeck；maxPages 1~3，默认 2 */
    private SlideDeck buildPreviewDeck(JsonNode requestSample, String themeCode, Integer maxPages) {
        int pages = maxPages == null ? 2 : Math.max(1, Math.min(3, maxPages));
        SlideDeck deck = null;
        JsonNode sample = requestSample;
        if (sample == null || sample.isNull()) {
            TeachPptTheme theme = findTheme(themeCode);
            if (theme != null && StringUtils.hasText(theme.getSampleJson())) {
                try {
                    sample = DeckCodec.readTree(theme.getSampleJson());
                } catch (Exception e) {
                    log.warn("主题示例稿件解析失败，回落内置示例: themeCode={}", themeCode);
                }
            }
        }
        if (sample != null && !sample.isNull()) {
            try {
                deck = DeckCodec.readDeck(sample.isArray() ? sample : sample, themeCode);
            } catch (Exception e) {
                log.warn("自定义示例稿件解析失败，回落内置示例: {}", e.getMessage());
            }
        }
        if (deck == null) {
            deck = SampleDeck.create(themeCode);
        }
        if (deck.getSlides().size() > pages) {
            List<Slide> slides = new ArrayList<>(deck.getSlides().subList(0, pages));
            deck.setSlides(slides);
        }
        return deck;
    }

    /** 解析可见主题令牌；不可见/不存在时回落默认令牌 + warning */
    private ThemeToken resolveVisibleToken(String themeCode, Long userId, List<ThemeIssue> warnings) {
        TeachPptTheme theme = findTheme(themeCode);
        if (theme == null || !isVisible(theme, userId) || theme.getIsActive() == null
                || theme.getIsActive() != 1) {
            warnings.add(new ThemeIssue("THEME_FALLBACK", "themeCode", "主题不存在或不可见，已使用默认主题"));
            return ThemeTokenParser.merge(ThemeTokenParser.defaults(), new ThemeToken());
        }
        return themeResolver.resolve(theme.getThemeCode());
    }

    /** 背景图宽高以资产实际值为准，覆盖前端不可信输入 */
    private void applyBgImageMetadata(ThemeToken token) {
        if (token.getBgImage() == null) {
            return;
        }
        int[] dim = assetService.dimensions(token.getBgImage().assetId());
        token.setBgImage(new ThemeToken.BgImage(
                token.getBgImage().assetId(), token.getBgImage().fitOrDefault(),
                token.getBgImage().opacityOrDefault(), dim[0], dim[1]));
    }

    private TeachPptTheme findTheme(String themeCode) {
        if (!StringUtils.hasText(themeCode)) {
            return null;
        }
        return themeMapper.selectOne(new LambdaQueryWrapper<TeachPptTheme>()
                .eq(TeachPptTheme::getThemeCode, themeCode));
    }

    private TeachPptTheme requireExisting(String themeCode) {
        TeachPptTheme theme = findTheme(themeCode);
        if (theme == null) {
            throw new BusinessException(ErrorMessageConstant.THEME_NOT_FOUND);
        }
        return theme;
    }

    private TeachPptTheme requireEditable(String themeCode, Long userId) {
        TeachPptTheme theme = requireExisting(themeCode);
        if (!isOwned(theme, userId)) {
            throw new BusinessException(ErrorCodeConstant.PPT_THEME_NOT_EDITABLE,
                    ErrorMessageConstant.PPT_THEME_NOT_EDITABLE_MSG);
        }
        return theme;
    }

    private boolean isOwned(TeachPptTheme theme, Long userId) {
        return theme.getIsCustom() != null && theme.getIsCustom() == 1
                && userId != null && userId.equals(theme.getTeacherId());
    }

    /** 系统主题所有人可见；自定义主题仅归属人可见 */
    private boolean isVisible(TeachPptTheme theme, Long userId) {
        return theme.getIsCustom() == null || theme.getIsCustom() == 0 || isOwned(theme, userId);
    }

    private boolean canReadTemplate(TeachPptTemplate template, Long userId) {
        return template.getIsSystem() != null && template.getIsSystem() == 1
                || userId != null && userId.equals(template.getTeacherId());
    }

    private String generateCode() {
        String code = "custom-" + UUID.randomUUID().toString().substring(0, 8);
        for (int i = 0; i < 3; i++) {
            Long count = themeMapper.selectCount(new LambdaQueryWrapper<TeachPptTheme>()
                    .eq(TeachPptTheme::getThemeCode, code));
            if (count == null || count == 0) {
                return code;
            }
            code = "custom-" + UUID.randomUUID().toString().substring(0, 8);
        }
        return code;
    }

    private void evict(String themeCode) {
        themeResolver.evict(themeCode);
        previewCache.evictTheme(themeCode);
    }

    private String joinIssues(List<ThemeIssue> issues) {
        String joined = issues.stream()
                .map(e -> (e.getField() == null ? "" : e.getField() + ": ") + e.getMessage())
                .collect(Collectors.joining("；"));
        return StringUtils.hasText(joined) ? joined : ErrorMessageConstant.PPT_THEME_TOKEN_INVALID_MSG;
    }
}
