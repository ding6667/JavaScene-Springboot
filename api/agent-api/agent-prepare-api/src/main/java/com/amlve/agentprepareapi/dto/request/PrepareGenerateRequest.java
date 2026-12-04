package com.amlve.agentprepareapi.dto.request;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 备课生成入参（JSON 请求体）。
 * <p>
 * 七类素材含大段中文与 JSON 数组，曾作为 @SpringQueryMap 拼进 URL，
 * 超过 Tomcat 请求行/头大小上限被直接 400；改为整体走请求体。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PrepareGenerateRequest {

    /** 备课请求（章节ID、五个开关、三个生成配置、风格令牌等） */
    private PrepareRequest request;

    /** 七类备课素材 */
    private TeachingMaterialDTO material;
}
