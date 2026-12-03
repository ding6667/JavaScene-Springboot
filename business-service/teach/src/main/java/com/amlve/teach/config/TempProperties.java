package com.amlve.teach.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 生成文件存储目录（前缀 temp）。Nacos 热更新后下一次读写文件即生效。
 */
@Data
@Component
@ConfigurationProperties(prefix = "temp")
public class TempProperties {

    /** 生成文件根目录（PPT、导出留档） */
    private String commonFile;

    private String unzip;

    private String zip;

    /** 生成文件保留天数 */
    private long expireTime = 7;
}
