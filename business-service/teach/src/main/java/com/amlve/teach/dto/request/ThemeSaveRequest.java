package com.amlve.teach.dto.request;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 新建（themeCode 空）或更新（themeCode 非空，须为本人自定义主题） */
@Data
public class ThemeSaveRequest {

    /** 为空=新建；非空=更新 */
    @Pattern(regexp = "^[a-z0-9][a-z0-9-]{2,63}$", message = "主题编码格式不合法")
    private String themeCode;

    @NotBlank(message = "主题名称不能为空")
    @Size(max = 128, message = "主题名称不能超过128字")
    private String name;

    @Size(max = 200, message = "主题说明不能超过200字")
    private String description;

    /** 新建时作为合并基底（预置主题或本人主题） */
    @Size(max = 64, message = "基底主题编码过长")
    private String baseThemeCode;

    /** 乐观锁；更新必填，新建忽略 */
    private Integer version;

    /** 未保存令牌（允许只传改动项，服务端与基底合并） */
    private JsonNode tokens;

    /** 示例稿件完整 SlideDeck JSON（1~3 页）；null=恢复默认示例 */
    private JsonNode sampleJson;
}
