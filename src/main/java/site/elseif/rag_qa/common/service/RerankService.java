package site.elseif.rag_qa.common.service;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 重排序服务
 */
@Service
public class RerankService {

    private final RestTemplate restTemplate;

    @Value("${dmx.rerank.api-key}")
    private String apiKey;

    @Value("${dmx.rerank.api-url}")
    private String apiUrl;

    @Value("${dmx.rerank.model}")
    private String rerankModel;

    public RerankService() {
        this.restTemplate = new RestTemplate();
    }

    /**
     * 重排序
     * @param query 查询问题
     * @param documents 待排序的文档列表
     * @param topN 返回前N个结果
     * @return 排序后的文档索引和分数
     */
    public Map<Integer, Float> rerank(String query, List<String> documents, int topN) {
        // 构造请求头
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", apiKey);

        // 构造请求体
        RerankRequest request = new RerankRequest();
        request.setModel(rerankModel);
        request.setQuery(query);
        request.setDocuments(documents);
        request.setTopN(topN);
        request.setReturnDocuments(false); // 不需要返回原文，只要索引和分数

        HttpEntity<RerankRequest> entity = new HttpEntity<>(request, headers);
        RerankResponse response = restTemplate.postForObject(apiUrl, entity, RerankResponse.class);

        if (response == null || response.getResults() == null) {
            throw new RuntimeException("重排序API返回空结果");
        }

        return response.getResults().stream()
                .collect(Collectors.toMap(
                        RerankResult::getIndex,
                        result -> result.getRelevanceScore().floatValue()
                ));
    }

    /**
     * 重排序请求DTO
     */
    @Data
    private static class RerankRequest {
        private String model;
        private String query;
        private List<String> documents;
        @JsonProperty("top_n")
        private Integer topN;
        @JsonProperty("return_documents")
        private Boolean returnDocuments;
        @JsonProperty("max_chunks_per_doc")
        private Integer maxChunksPerDoc = 5;
        @JsonProperty("overlap_tokens")
        private Integer overlapTokens = 20;
    }

    /**
     * 重排序响应DTO
     */
    @Data
    private static class RerankResponse {
        private List<RerankResult> results;
    }

    /**
     * 重排序结果项
     */
    @Data
    private static class RerankResult {
        private Integer index;
        @JsonProperty("relevance_score")
        private Double relevanceScore;
    }
}
