package com.amlve.common.security.config;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * 配置热更新装配：Nacos 刷新事件到达后重绑定全部 @ConfigurationProperties Bean。
 * spring-configuration-metadata 无额外要求；仅依赖 spring-cloud-context 的事件类型。
 */
@AutoConfiguration
public class ConfigHotReloadAutoConfiguration {

    @Bean
    public ConfigHotReloadListener configHotReloadListener() {
        return new ConfigHotReloadListener();
    }
}
