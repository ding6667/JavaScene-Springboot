package com.amlve.teach.dto.response;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 备课记录详情响应（教师端，含五类材料全文）
 */
@Data
public class PrepareRecordDetailResponse {

    /** 备课记录ID */
    private Long id;

    /** 关联教材章节ID */
    private Long chapterId;

    /** 教案内容（Markdown） */
    private String lessonPlan;

    /** 重难点清单（Markdown） */
    private String keyPoints;

    /** 课后习题（Markdown） */
    private String homework;

    /** 上机实训方案（Markdown） */
    private String lab;

    /**
     * PPT 三态：0=无课件，1=有课件·文件未产出，2=文件就绪（与列表接口口径一致）
     */
    private Integer pptStatus;

    /**
     * PPT文件路径。
     * 仅在文件真实存在（pptStatus=2）时返回；否则返回 null，前端按需调下载接口触发补生成。
     */
    private String pptxUrl;

    /** 生成使用的PPT模板ID（待 teach_ppt 增加 template_id 列后落库，当前降级返回 null） */
    private Long templateId;

    /** 状态（1=成功，0=失败，2=生成中），前端据此判断轮询是否结束 */
    private Integer status;

    /** 状态中文名 */
    private String statusDesc;

    /** 失败原因（status=0 时有值） */
    private String errorMsg;

    /** 备课时间 */
    private LocalDateTime createTime;

    /** 拆页后页数；null 表示无 IR */
    private Integer slideCount;

    /** 生成时使用的主题码（预览需要） */
    private String themeCode;

    /** 主题令牌（预览着色与字体角色解析） */
    private Object themeTokens;

    /** 是否显示预览入口（与列表口径一致） */
    private Boolean previewAvailable;
}
