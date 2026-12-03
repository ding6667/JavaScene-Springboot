package com.amlve.teach.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 备课 PPT 渲染配置（teach.ppt.*）。
 */
@Data
@Component
@ConfigurationProperties(prefix = "teach.ppt")
public class TeachPptProperties {

    /** 打包度量字体 */
    private String fontResource = "classpath:/ppt/fonts/NotoSansSC-Regular.ttf";

    /** 未指定主题时的兜底主题码 */
    private String defaultTheme = "java-default";

    private Fit fit = new Fit();

    private Preview preview = new Preview();

    private Theme theme = new Theme();

    private Generation generation = new Generation();

    @Data
    public static class Fit {
        /** 档1 最多降几 pt */
        private int minShrink = 3;
        /** 高度安全系数 */
        private double safetyFactor = 0.94;
        /** 常规主题横向安全系数 */
        private double widthSafety = 0.96;
        /** 衬线主题（java-minimal）横向安全系数 */
        private double serifWidthSafety = 0.90;
        /** 档2 保留比例 */
        private double trimRatio = 0.7;
        /** 档3 单页最多拆几页 */
        private int maxSplitPages = 3;
    }

    @Data
    public static class Theme {
        /** 主题背景图资产子目录（相对 temp.commonFile） */
        private String assetsDir = "theme-asset";
        /** 单文件上限（字节） */
        private long bgMaxBytes = 5 * 1024 * 1024L;
        private int bgMinWidth = 640;
        private int bgMinHeight = 360;
        /** 处理后 origin 长边上限（像素） */
        private int bgMaxSide = 1920;
        /** 孤儿资产清理开关（每小时一次） */
        private boolean orphanCleanupEnabled = true;
        /** 字体白名单（逗号分隔，Nacos 可热更新） */
        private String fontWhitelist = "Microsoft YaHei,SimSun,Noto Serif SC,Consolas,Courier New";
    }

    @Data
    public static class Preview {
        /** 预览结果缓存条目 */
        private int cacheSize = 200;
        /** 预览缓存 TTL（秒） */
        private long cacheTtlSeconds = 600;
    }

    @Data
    public static class Generation {
        /** 页数校验最大生成次数：首轮 + (maxAttempts-1) 次回炉，Nacos 可热更新并随请求传给智能体 */
        private int maxAttempts = 4;
    }
}