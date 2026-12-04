package com.amlve.dialogue.configuration;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * OpenAI 兼容聊天参数（前缀 spring.ai.openai）。与 Spring AI 自身绑定共存，
 * 本类只服务 dialogue 手工构建 ChatClient 的场景；Nacos 热更新后下一次建链生效。
 */
@Data
@Component
@ConfigurationProperties(prefix = "spring.ai.openai")
public class AiChatProperties {

    private String baseUrl;

    private String apiKey;

    private Chat chat = new Chat();

    @Data
    public static class Chat {
        private Options options = new Options();
    }

    @Data
    public static class Options {
        private String model = "auto";
        private Double temperature = 0.7;
        private Double frequencyPenalty = 0.0;
        private Double presencePenalty = 0.0;
        private Integer maxTokens = 1000;
    }
}
