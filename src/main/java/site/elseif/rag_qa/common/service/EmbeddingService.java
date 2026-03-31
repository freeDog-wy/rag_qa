package site.elseif.rag_qa.common.service;

import ai.z.openapi.ZhipuAiClient;
import ai.z.openapi.service.embedding.EmbeddingCreateParams;
import ai.z.openapi.service.embedding.EmbeddingResponse;
import lombok.extern.slf4j.Slf4j;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import java.util.List;

/**
 * 向量化服务
 */
@Slf4j
@Service
public class EmbeddingService {

    private final ZhipuAiClient zhipuClient;

    @Value("${zhipu.embedding-model}")
    private String embeddingModel;

    @Value("${zhipu.embedding-dimensions}")
    private Integer dimensions;

    public EmbeddingService(ZhipuAiClient zhipuClient) {
        this.zhipuClient = zhipuClient;
    }

    /**
     * 生成文本向量
     */
    public List<Float> embed(String text) {
        EmbeddingCreateParams request = EmbeddingCreateParams.builder()
                .model(embeddingModel)
                .input(List.of(text))
                .dimensions(dimensions)
                .build();
        EmbeddingResponse response = zhipuClient.embeddings().createEmbeddings(request);
        if (response.isSuccess() && response.getData() != null && !response.getData().getData().isEmpty()) {
            return response.getData().getData().get(0).getEmbedding().stream()
                    .map(Double::floatValue)
                    .toList();
        }
        throw new RuntimeException("向量化失败：" + response.getMsg());
    }

    /**
     * 批量生成向量
     */
    public List<List<Float>> batchEmbed(List<String> texts) {
        EmbeddingCreateParams request = EmbeddingCreateParams.builder()
                .model(embeddingModel)
                .input(texts)
                .dimensions(dimensions)
                .build();
        EmbeddingResponse response = zhipuClient.embeddings().createEmbeddings(request);
        if (response.isSuccess() && response.getData() != null) {
            // log.debug("文本向量长度: " + response.getData().getData().getFirst().getEmbedding().size());
            return response.getData().getData().stream()
                .map(embedding -> embedding.getEmbedding().stream()
                        .map(Double::floatValue)
                        .toList()
                ).toList();
        }
        throw new RuntimeException("批量向量化失败：" + response.getMsg());
    }
}
