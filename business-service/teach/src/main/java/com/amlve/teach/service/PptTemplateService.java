package com.amlve.teach.service;

import com.amlve.teach.dto.request.PptTemplateSaveRequest;
import com.amlve.teach.dto.response.PptTemplateDetailVO;
import com.amlve.teach.dto.response.PptTemplateResponse;
import com.amlve.teach.dto.response.ThemeBriefResponse;
import com.amlve.teach.dto.response.ThemeDetailResponse;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * PPT 模板管理：系统模板 + 教师自定义模板的查询与维护
 */
public interface PptTemplateService {

    /**
     * 模板列表：系统预设模板 + 当前教师自定义模板（按 sort_order 升序）
     */
    List<PptTemplateResponse> listTemplates();

    /**
     * 模板详情（含 structure_md 全文）；自定义模板校验归属，系统模板所有教师可查
     */
    PptTemplateDetailVO getTemplateDetail(Long templateId);

    /**
     * 保存自定义模板：id 为空新增，非空修改本人模板；系统模板一律拒绝
     *
     * @return 模板ID
     */
    Long saveTemplate(PptTemplateSaveRequest request);

    /**
     * 外观主题列表（读 teach_ppt_theme，附带 3 个代表色色卡）
     */
    List<ThemeBriefResponse> listThemes();

    /**
     * 外观主题详情（含主题令牌 tokens 与 2 页示例 DrawOp）
     */
    @NotNull(message = "主题编码不能为空")
    ThemeDetailResponse getThemeDetail(String code);
}
