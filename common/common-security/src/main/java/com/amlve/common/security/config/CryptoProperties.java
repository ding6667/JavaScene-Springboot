package com.amlve.common.security.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 用户敏感数据加解密密钥（前缀 app.crypto）。system 与 dialogue 共用同一组密钥。
 */
@Data
@ConfigurationProperties(prefix = "app.crypto")
public class CryptoProperties {

    private String masterPassword;

    private String salt;
}
