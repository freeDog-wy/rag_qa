package site.elseif.rag_qa.config;

import com.cohere.api.Cohere;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Cohere配置类
 */
@Configuration
public class CohereConfig {

    @Value("${cohere.api-key}")
    private String apiKey;

    @Bean
    public Cohere cohereClient() {
        return Cohere.builder()
                .token(apiKey)
                .maxRetries(1)
                .build();
    }
}
