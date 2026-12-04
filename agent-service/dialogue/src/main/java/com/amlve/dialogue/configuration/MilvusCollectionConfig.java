package com.amlve.dialogue.configuration;

import io.milvus.client.MilvusServiceClient;
import io.milvus.param.IndexType;
import io.milvus.param.MetricType;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.milvus.MilvusVectorStore;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 多集合 Milvus 配置
 * 为不同业务场景创建独立的 MilvusVectorStore Bean（参数来自 MilvusProperties，Nacos 热更新）
 */
@Configuration
@RequiredArgsConstructor
public class MilvusCollectionConfig {

    private final MilvusProperties milvusProperties;

    /**
     * 意图识别集合 - 用于 RouterLlmServiceImpl
     * 存储意图模板，用于相似度匹配识别用户意图
     */
    @Bean("intentVectorStore")
    public MilvusVectorStore intentVectorStore(@Qualifier("dashscopeEmbeddingModel") EmbeddingModel embeddingModel, MilvusServiceClient milvusServiceClient) {
        return MilvusVectorStore.builder(milvusServiceClient, embeddingModel)
                .collectionName(milvusProperties.getCollectionNames().getIntention())
                .embeddingDimension(milvusProperties.getEmbeddingDimension())
                .indexType(IndexType.valueOf(milvusProperties.getIndexType()))
                .metricType(MetricType.valueOf(milvusProperties.getMetricType()))
                .build();
    }

    /**
     * 通用集合 - 用于 AIConfig 中的 Advisor
     */
    @Bean("studentResultVectorStore")
    public MilvusVectorStore studentResultVectorStore(@Qualifier("dashscopeEmbeddingModel") EmbeddingModel embeddingModel, MilvusServiceClient milvusServiceClient) {
        return MilvusVectorStore.builder(milvusServiceClient, embeddingModel)
                .collectionName(milvusProperties.getCollectionNames().getStudentResult())
                .embeddingDimension(milvusProperties.getEmbeddingDimension())
                .indexType(IndexType.valueOf(milvusProperties.getIndexType()))
                .metricType(MetricType.valueOf(milvusProperties.getMetricType()))
                .build();
    }
}
