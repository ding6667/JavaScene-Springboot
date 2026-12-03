package com.amlve.system.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 账号相关默认值（前缀 app）。Nacos 热更新后即刻生效（按调用时读取）。
 */
@Data
@Component
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    private User user = new User();

    private Admin admin = new Admin();

    @Data
    public static class User {
        /** 新建/重置用户的默认密码 */
        private String defaultPassword = "123456";
    }

    @Data
    public static class Admin {
        /** 管理员注册初始化密钥，空表示禁止自助注册 */
        private String initKey;
    }
}
