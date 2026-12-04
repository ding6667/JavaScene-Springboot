package com.amlve.common.security.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 下游服务免鉴权路径（前缀 com.amlve.security），逗号分隔。
 * 注意：安全过滤链在启动时一次性装配，修改后需重启服务才生效（本属性不承诺热更新）。
 */
@Data
@ConfigurationProperties(prefix = "com.amlve.security")
public class SecurityProperties {

    private String excludePaths = "/api/user/auth/**";
}
