package site.elseif.rag_qa.common.service;

import ai.z.openapi.ZhipuAiClient;
import ai.z.openapi.service.model.ChatCompletionCreateParams;
import ai.z.openapi.service.model.ChatCompletionResponse;
import ai.z.openapi.service.model.ChatMessage;
import ai.z.openapi.service.model.ChatMessageRole;
import ai.z.openapi.service.model.ChatThinking;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import java.util.List;

/**
 * LLM服务类
 */
@Service
public class LLMService {

    private final ZhipuAiClient zhipuClient;

    @Value("${zhipu.chat-model}")
    private String defaultChatModel;

    public LLMService(ZhipuAiClient zhipuClient) {
        this.zhipuClient = zhipuClient;
    }

    /**
     * 流式聊天
     */
    public Flux<String> streamChat(String systemPrompt, String userPrompt, String model) {
        ChatMessage systemMessage = new ChatMessage(ChatMessageRole.SYSTEM.value(), systemPrompt);
        ChatMessage userMessage = new ChatMessage(ChatMessageRole.USER.value(), userPrompt);
        ChatCompletionCreateParams request = ChatCompletionCreateParams.builder()
                .model(model != null ? model : defaultChatModel)
                .messages(List.of(systemMessage, userMessage))
                .thinking(ChatThinking.builder().type("enable").build())
                .stream(true)
                .maxTokens(65536)
                .temperature(1.0f)
                .build();

        ChatCompletionResponse response = zhipuClient.chat().createChatCompletion(request);

        if (!response.isSuccess()) {
            return Flux.error(new RuntimeException("流式调用失败：" + response.getMsg()));
        }

        // 将SDK返回的Flowable转换为Flux
        return Flux.from(response.getFlowable())
                .filter(data -> data.getChoices() != null && !data.getChoices().isEmpty())
                .map(data -> {
                    String content = data.getChoices().get(0).getDelta().getContent();
                    return content != null ? content : "";
                });
    }

    /**
     * 非流式聊天
     */
    public String chat(String systemPrompt, String userPrompt, String model) {
        ChatMessage systemMessage = new ChatMessage(ChatMessageRole.SYSTEM.value(), systemPrompt);
        ChatMessage userMessage = new ChatMessage(ChatMessageRole.USER.value(), userPrompt);
        ChatCompletionCreateParams request = ChatCompletionCreateParams.builder()
                .model(model != null ? model : defaultChatModel)
                .messages(List.of(systemMessage, userMessage))
                .stream(false)
                .maxTokens(65536)
                .temperature(1.0f)
                .build();
        ChatCompletionResponse response = zhipuClient.chat().createChatCompletion(request);
        if (response.isSuccess()) {
            return (String) response.getData().getChoices().getFirst().getMessage().toString();
        }
        throw new RuntimeException("LLM调用失败：" + response.getMsg());
    }
}
