package site.elseif.rag_qa.config;

import ai.z.openapi.ZhipuAiClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 智谱GLM配置类
 */
@Configuration
public class ZhipuConfig {

    @Value("${zhipu.api-key}")
    private String apiKey;

    @Bean
    public ZhipuAiClient zhipuClient() {
        return new ZhipuAiClient.Builder()
                .ofZHIPU()
                .apiKey(apiKey)
                .build();
    }
}
