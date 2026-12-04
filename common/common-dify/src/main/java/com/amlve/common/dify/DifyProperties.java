package com.amlve.common.dify;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Dify 连接参数与各工作流应用密钥（前缀 dify）。
 * <p>
 * Nacos 热更新：属性变更时配置属性 Bean 自动重绑定；
 * 工作流客户端（持有 base-url/超时）在 @RefreshScope 下随刷新重建。
 */
@Data
@ConfigurationProperties(prefix = "dify")
public class DifyProperties {

    /** Dify API 端点，如 http://localhost:5001/v1 */
    private String baseUrl;

    /** Dify 文件访问地址（前端拼图片/文件链接用） */
    private String fileBaseUrl;

    /** Dify 侧调用来源标识 */
    private String user = "javascene";

    /** 连接超时（秒） */
    private long connectTimeout = 10;

    /** 读取超时（秒），工作流可能跑几分钟 */
    private long readTimeout = 300;

    private String codeApiKey;
    private String prepareApiKey;
    private String qaApiKey;
    private String questionApiKey;
    private String scoreApiKey;

    /** 知识库 API 密钥（dataset- 开头） */
    private String datasetApiKey;

    /** 默认知识库 ID */
    private String datasetId;
}
