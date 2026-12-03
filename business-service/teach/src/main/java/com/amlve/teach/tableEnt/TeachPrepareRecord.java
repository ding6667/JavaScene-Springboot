package com.amlve.teach.tableEnt;

import com.amlve.common.entity.BaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 备课记录表实体，对应数据库 teach_prepare_record 表
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("teach_prepare_record")
public class TeachPrepareRecord extends BaseEntity {

    /** 主键，雪花ID（受理时即生成，可先返回给前端再后台回写） */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 关联教材章节ID */
    @TableField("chapter_id")
    private Long chapterId;

    /** 备课教师ID */
    @TableField("teacher_id")
    private Long teacherId;

    /** 教案内容（Markdown） */
    @TableField("lesson_plan")
    private String lessonPlan;

    /** 重难点清单（Markdown） */
    @TableField("key_points")
    private String keyPoints;

    /** 课后习题（Markdown） */
    private String homework;

    /** 上机实训方案（Markdown） */
    private String lab;

    /** 完整 SlideDeck JSON（含 schemaVersion，权威 IR） */
    @TableField("slides_json")
    private String slidesJson;

    /** 幻灯片页数（IR 拆页后结果；文件未产出也有值） */
    @TableField("slide_count")
    private Integer slideCount;

    /** PPT文件路径（当前文件指针；文件补生成后回填） */
    @TableField("pptx_url")
    private String pptxUrl;

    /** 生成 PPT 时使用的主题编码（teach_ppt_theme.theme_code），预览与补渲染按此还原 */
    @TableField("theme_code")
    private String themeCode;

    /** 状态（1=成功，0=失败，2=生成中），取值见 PrepareRecordStatusEnum */
    private Integer status;

    /** 错误信息 */
    @TableField("error_msg")
    private String errorMsg;
}
