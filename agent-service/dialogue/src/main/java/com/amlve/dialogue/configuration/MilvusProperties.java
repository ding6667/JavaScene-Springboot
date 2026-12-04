package com.amlve.dialogue.configuration;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Milvus 向量库参数（前缀 spring.ai.vectorstore.milvus）。与 Spring AI 自身绑定共存。
 * 注意：indexType/metricType 修改后仅影响新建集合，已有集合沿用创建时参数。
 */
@Data
@Component
@ConfigurationProperties(prefix = "spring.ai.vectorstore.milvus")
public class MilvusProperties {

    private int embeddingDimension = 1024;

    private String indexType = "IVF_FLAT";

    private String metricType = "COSINE";

    private Client client = new Client();

    private CollectionNames collectionNames = new CollectionNames();

    @Data
    public static class Client {
        private String host = "localhost";
        private int port = 19530;
        private String username;
        private String password;
    }

    @Data
    public static class CollectionNames {
        private String studentResult = "student_result";
        private String intention = "intention";
    }
}
