package com.amlve.teach.service;

import com.amlve.teach.dto.request.PptTemplatePreviewRequest;
import com.amlve.teach.dto.request.ThemeCopyRequest;
import com.amlve.teach.dto.request.ThemePreviewRequest;
import com.amlve.teach.dto.request.ThemeSaveRequest;
import com.amlve.teach.dto.request.ThemeValidateRequest;
import com.amlve.teach.dto.response.DeckPreviewResponse;
import com.amlve.teach.dto.response.ThemeEditResponse;
import com.amlve.teach.dto.response.ThemeSaveResponse;
import com.amlve.teach.dto.response.ThemeValidateResponse;

/** PPT 主题自定义：编辑读取/保存/校验/实时预览/复制/停用启停/模板骨架预览 */
public interface PptThemeService {

    ThemeEditResponse getEdit(String themeCode, Long userId);

    ThemeSaveResponse save(ThemeSaveRequest request, Long userId);

    ThemeValidateResponse validate(ThemeValidateRequest request);

    DeckPreviewResponse preview(ThemePreviewRequest request, Long userId);

    ThemeSaveResponse copy(ThemeCopyRequest request, Long userId);

    void updateStatus(String themeCode, boolean active, Long userId);

    DeckPreviewResponse previewTemplate(PptTemplatePreviewRequest request, Long userId);
}
