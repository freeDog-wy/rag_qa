package site.elseif.rag_qa.common.service;

import com.cohere.api.Cohere;
import com.cohere.api.requests.RerankRequest;
import com.cohere.api.types.RerankRequestDocumentsItem;
import com.cohere.api.types.RerankResponseResultsItem;
import com.cohere.api.types.RerankResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 重排序服务
 */
@Service
public class RerankService {

    private final Cohere cohereClient;

    @Value("${cohere.rerank-model}")
    private String rerankModel;

    public RerankService(Cohere cohereClient) {
        this.cohereClient = cohereClient;
    }

    /**
     * 重排序
     * @param query 查询问题
     * @param documents 待排序的文档列表
     * @param topN 返回前N个结果
     * @return 排序后的文档索引和分数
     */
    public Map<Integer, Float> rerank(String query, List<String> documents, int topN) {
        List<RerankRequestDocumentsItem> doc_list = documents.stream()
                                                            .map(RerankRequestDocumentsItem::of)
                                                            .toList();
        RerankRequest request = RerankRequest.builder()
                .query(query)
                .documents(doc_list)
                .topN(topN)
                .model(rerankModel)
                .build();
        RerankResponse response = cohereClient.rerank(request);
        return response.getResults().stream()
                .collect(
                    Collectors.toMap(
                        RerankResponseResultsItem::getIndex, RerankResponseResultsItem::getRelevanceScore
                    )
                );
    }
}
