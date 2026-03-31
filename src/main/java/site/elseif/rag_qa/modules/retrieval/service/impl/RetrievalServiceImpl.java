package site.elseif.rag_qa.modules.retrieval.service.impl;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.query_dsl.MatchQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.core.search.Hit;
import lombok.extern.slf4j.Slf4j;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import site.elseif.rag_qa.common.service.EmbeddingService;
import site.elseif.rag_qa.common.service.RerankService;
import site.elseif.rag_qa.modules.retrieval.domain.DocumentEs;
import site.elseif.rag_qa.modules.retrieval.service.RetrievalService;
import site.elseif.rag_qa.modules.retrieval.vo.RetrievalResultVO;

import java.io.IOException;
import java.util.*;

/**
 * 检索服务实现类
 */
@Slf4j
@Service
public class RetrievalServiceImpl implements RetrievalService {

    private final ElasticsearchClient elasticsearchClient;
    private final EmbeddingService embeddingService;
    private final RerankService rerankService;

    @Value("${retrieval.vector-top-n}")
    private Integer vectorTopN;

    @Value("${retrieval.keyword-top-n}")
    private Integer keywordTopN;

    @Value("${retrieval.rrf-k}")
    private Integer rrfK;

    @Value("${retrieval.rerank-top-n}")
    private Integer rerankTopN;

    public RetrievalServiceImpl(ElasticsearchClient elasticsearchClient, EmbeddingService embeddingService, RerankService rerankService) {
        this.elasticsearchClient = elasticsearchClient;
        this.embeddingService = embeddingService;
        this.rerankService = rerankService;
    }

    @Override
    public List<RetrievalResultVO> retrieve(String query, Long knowledgeBaseId) {
        try {
            // 1. 向量检索
            List<Hit<DocumentEs>> vectorHits = vectorSearch(query, knowledgeBaseId);
            // 2. 关键词检索
            List<Hit<DocumentEs>> keywordHits = keywordSearch(query, knowledgeBaseId);
            // 3. RRF结果融合
            Map<String, Double> rrfScores = rrfFusion(vectorHits, keywordHits);
            // 4. 合并结果
            Map<String, DocumentEs> docMap = new HashMap<>();
            vectorHits.forEach(hit -> docMap.put(hit.id(), hit.source()));
            keywordHits.forEach(hit -> docMap.putIfAbsent(hit.id(), hit.source()));
            // 5. 按RRF分数排序
            List<Map.Entry<String, Double>> sortedEntries = rrfScores.entrySet().stream()
                    .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                    .toList();
            // 6. 获取待重排序的文档
            List<String> documents = new ArrayList<>();
            List<DocumentEs> docList = new ArrayList<>();
            for (Map.Entry<String, Double> entry : sortedEntries) {
                DocumentEs doc = docMap.get(entry.getKey());
                if (doc != null) {
                    documents.add(doc.getContent());
                    docList.add(doc);
                }
            }
            if (documents.isEmpty()) {
                return List.of();
            }
            // 7. Cohere重排序（异常降级到RRF排序结果）
            List<RetrievalResultVO> results = new ArrayList<>();
            try {
                Map<Integer, Float> rerankScores = rerankService.rerank(query, documents, rerankTopN);
                // 封装重排序结果
                for (Map.Entry<Integer, Float> entry : rerankScores.entrySet()) {
                    int index = entry.getKey();
                    double score = entry.getValue();
                    DocumentEs doc = docList.get(index);
                    RetrievalResultVO vo = new RetrievalResultVO();
                    vo.setChunkId(doc.getChunkId());
                    vo.setDocumentId(doc.getDocumentId());
                    vo.setDocumentName(doc.getDocumentName());
                    vo.setContent(doc.getContent());
                    vo.setScore(score);
                    results.add(vo);
                }
                // 按重排序分数降序
                results.sort((a, b) -> Double.compare(b.getScore(), a.getScore()));
            } catch (Exception e) {
                log.warn("Cohere重排序调用失败，降级使用RRF排序结果: {}", e.getMessage());
                // 降级：直接使用RRF排序结果，取前rerankTopN个
                int limit = Math.min(rerankTopN, sortedEntries.size());
                for (int i = 0; i < limit; i++) {
                    Map.Entry<String, Double> entry = sortedEntries.get(i);
                    DocumentEs doc = docMap.get(entry.getKey());
                    if (doc != null) {
                        RetrievalResultVO vo = new RetrievalResultVO();
                        vo.setChunkId(doc.getChunkId());
                        vo.setDocumentId(doc.getDocumentId());
                        vo.setDocumentName(doc.getDocumentName());
                        vo.setContent(doc.getContent());
                        vo.setScore(entry.getValue()); // 使用RRF分数
                        results.add(vo);
                    }
                }
            }
            return results;
        } catch (Exception e) {
            log.debug("检索失败: {}", e.getMessage());
            e.printStackTrace();
            throw new RuntimeException("检索失败", e);
        }
    }

    /**
     * 向量检索
     */
    private List<Hit<DocumentEs>> vectorSearch(String query, Long knowledgeBaseId) throws IOException {
        List<Float> vector = embeddingService.embed(query);
        return elasticsearchClient.search(s -> s
                        .index("document_chunk")
                        .query(q -> q
                                .bool(b -> b
                                        .filter(f -> f.term(t -> t.field("knowledgeBaseId").value(knowledgeBaseId)))
                                        .must(m -> m
                                                .knn(k -> k
                                                        .field("vector")
                                                        .queryVector(vector)
                                                        .k(vectorTopN)
                                                        .numCandidates(vectorTopN * 2)
                                                )
                                        )
                                )
                        )
                        .size(vectorTopN),
                DocumentEs.class
        ).hits().hits();
    }

    /**
     * 关键词检索
     */
    private List<Hit<DocumentEs>> keywordSearch(String query, Long knowledgeBaseId) throws IOException {
        Query matchQuery = MatchQuery.of(m -> m
                .field("content")
                .query(query)
        )._toQuery();
        SearchResponse<DocumentEs> response = elasticsearchClient.search(s -> s
                        .index("document_chunk")
                        .query(q -> q
                                .bool(b -> b
                                        .filter(f -> f.term(t -> t.field("knowledgeBaseId").value(knowledgeBaseId)))
                                        .must(matchQuery)
                                )
                        )
                        .size(keywordTopN),
                DocumentEs.class
        );
        return response.hits().hits();
    }

    /**
     * RRF融合算法
     */
    private Map<String, Double> rrfFusion(List<Hit<DocumentEs>> vectorHits, List<Hit<DocumentEs>> keywordHits) {
        Map<String, Double> scores = new HashMap<>();
        // 处理向量检索结果
        for (int i = 0; i < vectorHits.size(); i++) {
            Hit<DocumentEs> hit = vectorHits.get(i);
            double score = 1.0 / (rrfK + i + 1);
            scores.merge(hit.id(), score, Double::sum);
        }
        // 处理关键词检索结果
        for (int i = 0; i < keywordHits.size(); i++) {
            Hit<DocumentEs> hit = keywordHits.get(i);
            double score = 1.0 / (rrfK + i + 1);
            scores.merge(hit.id(), score, Double::sum);
        }
        return scores;
    }
}
