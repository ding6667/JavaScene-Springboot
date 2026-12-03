package com.amlve.teach.tableEnt;

import com.amlve.common.entity.BaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;

/**
 * PPT 主题
 * <p>
 * 主题 CSS 作为配置数据存库，前端按 themeCode + version 动态拉取并缓存，
 * 新增/更新主题无需前端发版。
 *
 * @see TeachPptTemplate#getThemeCode()
 */
@EqualsAndHashCode(callSuper = true)
@Data
@Accessors(chain = true)
@TableName("teach_ppt_theme")
public class TeachPptTheme extends BaseEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键 */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 主题编码，被 teach_ppt_template.theme_code 引用（全局唯一） */
    private String themeCode;

    /** 主题名称，展示用 */
    private String name;

    /** 主题外观描述，展示用 */
    private String description;

    /** 主题令牌 JSON（颜色/字体/字号阶/间距/背景图），唯一令牌源 */
    private String tokenJson;

    /** 背景图资产文件名（与 token_json.bgImage.assetId 冗余，供清理任务扫描） */
    @TableField("bg_image")
    private String bgImageAssetId;

    /** 派生来源主题编码（另存为时记录） */
    private String baseThemeCode;

    /** 示例稿件 SlideDeck JSON（1~3 页，仅用于主题示例与实时预览） */
    private String sampleJson;

    /** 版本号，CSS 每次变更 +1，前端据此失效本地缓存 */
    private Integer version;

    /** 是否启用：1启用 0禁用 */
    @TableField("is_active")
    private Integer isActive;

    /** 排序号，越小越靠前 */
    private Integer sortOrder;

    /** 是否教师自定义：1=是，0=系统预置 */
    @TableField("is_custom")
    private Integer isCustom;

    /** 自定义主题归属教师ID（系统预置为 NULL） */
    @TableField("teacher_id")
    private Long teacherId;


}