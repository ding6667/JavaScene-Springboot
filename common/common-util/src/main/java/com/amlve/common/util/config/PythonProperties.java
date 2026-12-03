package com.amlve.common.util.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 本机 Python 与脚本路径（前缀 python）。Nacos 热更新后下一次调用即生效。
 */
@Data
@ConfigurationProperties(prefix = "python")
public class PythonProperties {

    /** Python 可执行命令（或绝对路径） */
    private String exe = "python";

    private Script script = new Script();

    @Data
    public static class Script {
        /** Markdown -> Word(.docx) 脚本路径 */
        private String mdToDocxPath;
        /** Word(.docx) -> Markdown 脚本路径 */
        private String docxToMdPath;
    }
}
