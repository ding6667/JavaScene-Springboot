package com.amlve.dialogue.service.serviceImpl;

import com.amlve.dialogue.configuration.AiChatProperties;
import com.amlve.dialogue.service.AiService;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AiServiceImpl implements AiService {

    private final AiChatProperties aiChatProperties;

    public ChatClient createChatClient(String model, String apiBase, String apiKey) {
        AiChatProperties.Options options = aiChatProperties.getChat().getOptions();
        return ChatClient.builder(OpenAiChatModel.builder()
                .openAiApi(OpenAiApi.builder()
                        .baseUrl(apiBase)
                        .apiKey(apiKey)
                        .build()
                ).defaultOptions(OpenAiChatOptions.builder()
                                .model(model)
                                .temperature(options.getTemperature())
                                .frequencyPenalty(options.getFrequencyPenalty())
                                .presencePenalty(options.getPresencePenalty())
                                .maxTokens(options.getMaxTokens())
                                .build())
                .build())
                .build();
    }

    public ChatClient createChatClient(String apiKey) {
        // 每次调用读取配置属性：Nacos 修改模型参数后无需重启
        return createChatClient(aiChatProperties.getChat().getOptions().getModel(),
                aiChatProperties.getBaseUrl(), apiKey);
    }


    public Flux<String> chat(String userApiKey, String userPrompt , String conversationId, String toolChoice , List<ToolCallback> toolsToUse) {
        var spec = createChatClient(userApiKey)
                .prompt()
                .user(userPrompt + toolChoice)
                .advisors(advisorSpec -> advisorSpec.param(ChatMemory.CONVERSATION_ID, conversationId));
        if (toolsToUse != null && !toolsToUse.isEmpty()) {
            spec = spec.toolCallbacks(toolsToUse);
        }
        return spec.stream().content();
    }

}
