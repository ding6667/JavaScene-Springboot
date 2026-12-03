package com.amlve.teach.controller;

import com.amlve.common.constant.ErrorCodeConstant;
import com.amlve.common.constant.ErrorMessageConstant;
import com.amlve.common.request.Result;
import com.amlve.common.utils.SecurityUtils;
import com.amlve.teach.dto.request.PptTemplatePreviewRequest;
import com.amlve.teach.dto.request.ThemeCopyRequest;
import com.amlve.teach.dto.request.ThemePreviewRequest;
import com.amlve.teach.dto.request.ThemeSaveRequest;
import com.amlve.teach.dto.request.ThemeStatusRequest;
import com.amlve.teach.dto.request.ThemeValidateRequest;
import com.amlve.teach.dto.response.DeckPreviewResponse;
import com.amlve.teach.dto.response.ThemeEditResponse;
import com.amlve.teach.dto.response.ThemeSaveResponse;
import com.amlve.teach.dto.response.ThemeValidateResponse;
import com.amlve.teach.ppt.asset.ThemeAssetService;
import com.amlve.teach.service.PptThemeService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * 主题自定义写接口与资产接口（教师端）。
 * 现有两个主题 GET 保持在 PptTemplateController 不动；两处共用同一个 PptThemeService。
 */
@Slf4j
@RestController
@RequestMapping("/api/teach/ppt/theme")
@RequiredArgsConstructor
public class PptThemeController {

    private final PptThemeService pptThemeService;

    private final ThemeAssetService themeAssetService;

    private final ObjectMapper objectMapper;

    @PreAuthorize("hasRole('TEACHER')")
    @GetMapping("/edit/{code}")
    public Result<ThemeEditResponse> edit(@PathVariable String code) {
        return Result.success(pptThemeService.getEdit(code, SecurityUtils.getUserId()));
    }

    @PreAuthorize("hasRole('TEACHER')")
    @PostMapping("/save")
    public Result<ThemeSaveResponse> save(@Valid @RequestBody ThemeSaveRequest request) {
        return Result.success(pptThemeService.save(request, SecurityUtils.getUserId()));
    }

    @PreAuthorize("hasRole('TEACHER')")
    @PostMapping("/validate")
    public Result<ThemeValidateResponse> validate(@RequestBody ThemeValidateRequest request) {
        return Result.success(pptThemeService.validate(request));
    }

    @PreAuthorize("hasRole('TEACHER')")
    @PostMapping("/preview")
    public Result<DeckPreviewResponse> preview(@RequestBody ThemePreviewRequest request) {
        return Result.success(pptThemeService.preview(request, SecurityUtils.getUserId()));
    }

    @PreAuthorize("hasRole('TEACHER')")
    @PostMapping("/copy")
    public Result<ThemeSaveResponse> copy(@Valid @RequestBody ThemeCopyRequest request) {
        return Result.success(pptThemeService.copy(request, SecurityUtils.getUserId()));
    }

    @PreAuthorize("hasRole('TEACHER')")
    @PutMapping("/{code}/status")
    public Result<Boolean> updateStatus(@PathVariable String code,
                                        @Valid @RequestBody ThemeStatusRequest request) {
        pptThemeService.updateStatus(code, Boolean.TRUE.equals(request.getActive()), SecurityUtils.getUserId());
        return Result.success(true);
    }

    @PreAuthorize("hasRole('TEACHER')")
    @PostMapping("/bg/upload")
    public Result<ThemeAssetService.UploadResult> upload(@RequestParam("file") MultipartFile file) {
        return Result.success(themeAssetService.upload(file, SecurityUtils.getUserId()));
    }

    /**
     * 背景图读取：需 TEACHER（鉴权头由 axios 携带）。
     * 未命中按项目口径返回 200 + Result(code=3006) 的 JSON，前端 blob 请求按 Content-Type 判断。
     */
    @PreAuthorize("hasRole('TEACHER')")
    @GetMapping("/bg/{assetId}")
    public void readAsset(@PathVariable String assetId,
                          @RequestParam(defaultValue = "origin") String variant,
                          HttpServletResponse response) throws IOException {
        byte[] bytes = themeAssetService.read(assetId, variant);
        if (bytes == null) {
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write(objectMapper.writeValueAsString(Result.error(
                    ErrorCodeConstant.PPT_THEME_ASSET_NOT_FOUND,
                    ErrorMessageConstant.PPT_THEME_ASSET_NOT_FOUND_MSG)));
            return;
        }
        response.setContentType(themeAssetService.contentType(assetId, variant));
        response.setContentLength(bytes.length);
        response.setHeader("Cache-Control", "private, max-age=86400, immutable");
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("ETag", "\"" + etag(bytes) + "\"");
        response.getOutputStream().write(bytes);
    }

    private String etag(byte[] bytes) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(bytes)).substring(0, 16);
        } catch (Exception e) {
            return String.valueOf(bytes.length);
        }
    }
}
