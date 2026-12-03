package com.amlve.agentqa.config;

import com.amlve.common.dify.DifyProperties;
import io.netty.channel.ChannelOption;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.netty.http.client.HttpClient;

import java.time.Duration;

/**
 * Dify 知识库通信配置
 * <p>
 * datasetApiKey / base-url / 超时来自 DifyProperties（Nacos 可热更新）；
 * @RefreshScope 让 WebClient 在配置变化后重建，默认认证头随之更新。
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
public class DifyClientConfig {

    private final DifyProperties difyProperties;

    @Bean("knowledgeDifyWebClient")
    @RefreshScope
    public WebClient difyWebClient() {
        String datasetApiKey = difyProperties.getDatasetApiKey();
        if (datasetApiKey == null || datasetApiKey.isBlank()) {
            log.warn("dify.dataset-api-key 未配置，Dify 知识库接口将不可用，请在 Nacos 配置中补齐");
        }
        HttpClient httpClient = HttpClient.create()
                .responseTimeout(Duration.ofSeconds(difyProperties.getReadTimeout()))
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS,
                        (int) Duration.ofSeconds(difyProperties.getConnectTimeout()).toMillis());
        return WebClient.builder()
                .baseUrl(difyProperties.getBaseUrl())
                .clientConnector(new ReactorClientHttpConnector(httpClient))
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + datasetApiKey)
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .codecs(configurer -> configurer.defaultCodecs().maxInMemorySize(16 * 1024 * 1024))
                .build();
    }
}
