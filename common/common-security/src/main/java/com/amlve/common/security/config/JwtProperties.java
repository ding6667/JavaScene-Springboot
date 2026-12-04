package com.amlve.common.security.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * JWT 密钥与有效期（前缀 jwt）。Nacos 热更新：密钥变更后新签发的 token 用新密钥，
 * 旧 token 随之失效（开发期可接受，生产变更密钥应选低峰期）。
 */
@Data
@ConfigurationProperties(prefix = "jwt")
public class JwtProperties {

    /** HS256 密钥，至少 32 字节 */
    private String secret;

    /** 有效期（毫秒） */
    private long expiration = 86400000L;
}
