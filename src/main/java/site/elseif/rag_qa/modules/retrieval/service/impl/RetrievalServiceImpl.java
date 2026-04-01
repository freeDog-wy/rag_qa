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
 * 
 * 测试模式说明：
 * 设置 retrieval.test-mode=true 开启测试日志
 * 测试日志会输出向量检索、关键词检索、RRF融合、Rerank各阶段详细结果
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

    /**
     * 测试模式开关 - 设置为 true 开启详细测试日志
     * 测试完后改为 false 关闭
     */
    @Value("${retrieval.test-mode:false}")
    private boolean testMode;

    public RetrievalServiceImpl(ElasticsearchClient elasticsearchClient, EmbeddingService embeddingService, RerankService rerankService) {
        this.elasticsearchClient = elasticsearchClient;
        this.embeddingService = embeddingService;
        this.rerankService = rerankService;
    }

    @Override
    public List<RetrievalResultVO> retrieve(String query, Long knowledgeBaseId) {
        try {
            // ========== 测试日志：记录查询开始 ==========
            long queryStartTime = System.currentTimeMillis();
            if (testMode) {
                log.info("========== 检索测试开始 ==========");
                log.info("[查询] {}", query);
                log.info("[知识库ID] {}", knowledgeBaseId);
            }

            // 1. 向量检索
            long vectorStart = System.currentTimeMillis();
            List<Hit<DocumentEs>> vectorHits = vectorSearch(query, knowledgeBaseId);
            long vectorTime = System.currentTimeMillis() - vectorStart;

            // 2. 关键词检索
            long keywordStart = System.currentTimeMillis();
            List<Hit<DocumentEs>> keywordHits = keywordSearch(query, knowledgeBaseId);
            long keywordTime = System.currentTimeMillis() - keywordStart;

            // 3. RRF结果融合
            Map<String, Double> rrfScores = rrfFusion(vectorHits, keywordHits);

            // ========== 测试日志：向量检索结果 ==========
            if (testMode) {
                log.info("");
                log.info("--- 向量检索结果 (耗时: {}ms, Top-{}) ---", vectorTime, vectorTopN);
                for (int i = 0; i < Math.min(5, vectorHits.size()); i++) {
                    Hit<DocumentEs> hit = vectorHits.get(i);
                    String content = hit.source() != null ? truncateContent(hit.source().getContent(), 80) : "null";
                    log.info("  [{}] {} | 文档: {} | 分数: {}", 
                             i + 1, content, hit.source() != null ? hit.source().getDocumentName() : "null", hit.score());
                }
                if (vectorHits.size() > 5) {
                    log.info("  ... 还有 {} 条结果", vectorHits.size() - 5);
                }
            }

            // ========== 测试日志：关键词检索结果 ==========
            if (testMode) {
                log.info("");
                log.info("--- 关键词检索结果 (耗时: {}ms, Top-{}) ---", keywordTime, keywordTopN);
                for (int i = 0; i < Math.min(5, keywordHits.size()); i++) {
                    Hit<DocumentEs> hit = keywordHits.get(i);
                    String content = hit.source() != null ? truncateContent(hit.source().getContent(), 80) : "null";
                    log.info("  [{}] {} | 文档: {} | 分数: {}", 
                             i + 1, content, hit.source() != null ? hit.source().getDocumentName() : "null", hit.score());
                }
                if (keywordHits.size() > 5) {
                    log.info("  ... 还有 {} 条结果", keywordHits.size() - 5);
                }
            }

            // 4. 合并结果
            Map<String, DocumentEs> docMap = new HashMap<>();
            vectorHits.forEach(hit -> docMap.put(hit.id(), hit.source()));
            keywordHits.forEach(hit -> docMap.putIfAbsent(hit.id(), hit.source()));

            // 5. 按RRF分数排序
            List<Map.Entry<String, Double>> sortedEntries = rrfScores.entrySet().stream()
                    .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                    .toList();

            // ========== 测试日志：RRF融合结果 ==========
            if (testMode) {
                log.info("");
                log.info("--- RRF融合结果 (Top-{}) ---", rerankTopN);
                int rrfShowCount = Math.min(5, sortedEntries.size());
                for (int i = 0; i < rrfShowCount; i++) {
                    Map.Entry<String, Double> entry = sortedEntries.get(i);
                    DocumentEs doc = docMap.get(entry.getKey());
                    if (doc != null) {
                        String content = truncateContent(doc.getContent(), 80);
                        log.info("  [{}] RRF分数:{:.4f} | {} | 文档:{}", 
                                 i + 1, entry.getValue(), content, doc.getDocumentName());
                    }
                }
                if (sortedEntries.size() > 5) {
                    log.info("  ... 还有 {} 条结果", sortedEntries.size() - 5);
                }
            }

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
                if (testMode) {
                    log.info("========== 检索测试结束：无结果 ==========");
                }
                return List.of();
            }

            // ========== 测试日志：记录纯向量 Top-N 作为对比基准 ==========
            if (testMode) {
                log.info("");
                log.info("--- 纯向量检索 Top-{} (作为对比基准) ---", rerankTopN);
                for (int i = 0; i < Math.min(rerankTopN, vectorHits.size()); i++) {
                    Hit<DocumentEs> hit = vectorHits.get(i);
                    if (hit.source() != null) {
                        String content = truncateContent(hit.source().getContent(), 80);
                        log.info("  [{}] {} | 文档:{}", i + 1, content, hit.source().getDocumentName());
                    }
                }
            }

            // 7. 重排序（异常降级到RRF排序结果）
            List<RetrievalResultVO> results = new ArrayList<>();
            long rerankStart = System.currentTimeMillis();
            boolean rerankSuccess = false;
            try {
                Map<Integer, Float> rerankScores = rerankService.rerank(query, documents, rerankTopN);
                long rerankTime = System.currentTimeMillis() - rerankStart;
                rerankSuccess = true;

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

                // ========== 测试日志：Rerank 结果 ==========
                if (testMode) {
                    log.info("");
                    log.info("--- Rerank 精排结果 (耗时: {}ms) ---", rerankTime);
                    for (int i = 0; i < results.size(); i++) {
                        RetrievalResultVO vo = results.get(i);
                        String content = truncateContent(vo.getContent(), 80);
                        log.info("  [{}] 分数:{:.4f} | {} | 文档:{}", 
                                 i + 1, vo.getScore(), content, vo.getDocumentName());
                    }
                }

            } catch (Exception e) {
                long rerankTime = System.currentTimeMillis() - rerankStart;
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

                if (testMode) {
                    log.info("");
                    log.info("--- Rerank 失败，降级使用 RRF 结果 ---");
                }
                throw new RuntimeException(e);
            }

            // ========== 测试日志：最终对比总结 ==========
            if (testMode) {
                log.info("");
                log.info("========== 检索对比总结 ==========");
                log.info("[总耗时] {}ms (向量:{}ms + 关键词:{}ms + RRF/Rerank)", 
                         System.currentTimeMillis() - queryStartTime, vectorTime, keywordTime);
                
                // 对比 Top-3 结果差异
                log.info("");
                log.info("[Top-3 结果对比]");
                // 改为这样写
                log.info(String.format("%-5s-+-%-30s-+-%-30s", "", "", "").replace(' ', '-'));

                
                for (int i = 0; i < 3; i++) {
                    String vectorResult = "";
                    String rerankResult = "";
                    
                    if (i < vectorHits.size() && vectorHits.get(i).source() != null) {
                        vectorResult = truncateContent(vectorHits.get(i).source().getDocumentName(), 28);
                    }
                    if (i < results.size()) {
                        rerankResult = truncateContent(results.get(i).getDocumentName(), 28);
                    }
                    
                    log.info(String.format("%5s | %30s | %30s", i+1, vectorResult, rerankResult));
                    
                }
                
                // 检查顺序是否变化
                boolean orderChanged = false;
                int compareCount = Math.min(3, Math.min(vectorHits.size(), results.size()));
                for (int i = 0; i < compareCount; i++) {
                    Long vectorChunkId = vectorHits.get(i).source() != null ? vectorHits.get(i).source().getChunkId() : null;
                    Long rerankChunkId = results.get(i).getChunkId();
                    if (vectorChunkId != null && !vectorChunkId.equals(rerankChunkId)) {
                        orderChanged = true;
                        break;
                    }
                }
                
                log.info("");
                if (orderChanged) {
                    log.info("[结论] Rerank 改变了结果顺序 - 混合检索有效果！");
                } else {
                    log.info("[结论] Rerank 未改变结果顺序");
                }
                log.info("==================================");
            }

            return results;
        } catch (Exception e) {
            log.debug("检索失败: {}", e.getMessage());
            e.printStackTrace();
            throw new RuntimeException("检索失败", e);
        }
    }

    /**
     * 截断内容并添加省略号
     */
    private String truncateContent(String content, int maxLength) {
        if (content == null) return "null";
        if (content.length() <= maxLength) return content;
        return content.substring(0, maxLength) + "...";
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
