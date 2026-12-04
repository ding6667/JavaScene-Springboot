package com.amlve.teach.service;

import com.amlve.common.request.Result;
import com.amlve.teach.dto.response.DeckPreviewResponse;

/** PPT 在线预览（不生成文件，只跑「解析 → 版式 → DrawOp」） */
public interface PptPreviewService {

    /**
     * 业务结果统一 HTTP 200，用 Result.code 区分：
     * 200 成功；3002 无 IR 不可预览（前端隐藏入口）；3003 DrawOp 构建失败（弹层内重试）。
     * 归属校验沿用现有控制器口径（BusinessException）。
     */
    Result<DeckPreviewResponse> preview(Long recordId);
}