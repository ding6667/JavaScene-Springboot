package com.amlve.teach.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** 主题背景图孤儿清理需要定时任务；独立配置便于整体关闭 */
@Configuration
@EnableScheduling
public class PptThemeSchedulingConfig {
}
