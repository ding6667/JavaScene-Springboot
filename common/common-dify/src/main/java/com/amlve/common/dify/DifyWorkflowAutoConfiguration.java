package com.amlve.common.dify;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.context.annotation.Bean;

/**
 * 只有配了 dify.base-url 的服务才装配工作流客户端；user 用各服务自己的标识，
 * 保持迁移前后在 Dify 侧看到的调用来源一致。
 * <p>
 * @RefreshScope：Nacos 修改 base-url / 超时后，客户端随配置刷新重建；API 密钥由调用方逐次读取。
 */
@AutoConfiguration
@ConditionalOnProperty("dify.base-url")
@EnableConfigurationProperties(DifyProperties.class)
public class DifyWorkflowAutoConfiguration {

    @Bean
    @RefreshScope
    @ConditionalOnMissingBean
    public DifyWorkflowClient difyWorkflowClient(DifyProperties properties) {
        return new DifyWorkflowClient(properties.getBaseUrl(), properties.getReadTimeout(),
                properties.getConnectTimeout(), properties.getUser());
    }
}
