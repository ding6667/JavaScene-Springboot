package com.amlve.gateway.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 网关鉴权配置（前缀 com.amlve.gateway）。publicPaths 按请求实时读取，支持 Nacos 热更新。
 * <p>
 * 类名不能叫 GatewayProperties：Spring Cloud Gateway 自带同名 Bean（gatewayProperties），
 * 会因 Bean 重名导致启动失败。
 */
@Data
@Component
@ConfigurationProperties(prefix = "com.amlve.gateway")
public class GatewayAuthProperties {

    /** 免鉴权路径，Ant 风格 */
    private List<String> publicPaths = new ArrayList<>();
}
