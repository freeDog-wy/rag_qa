package site.elseif.rag_qa.modules.retrieval.service;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.KnnSearch;
import co.elastic.clients.elasticsearch._types.mapping.DenseVectorSimilarity;
import co.elastic.clients.elasticsearch.core.BulkRequest;
import co.elastic.clients.elasticsearch.core.BulkResponse;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.core.bulk.BulkOperation;
import co.elastic.clients.elasticsearch.core.search.Hit;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import site.elseif.rag_qa.modules.retrieval.domain.DocumentEs;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Elasticsearch操作服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ElasticsearchService {

    private final ElasticsearchClient esClient;

    @Value("${zhipu.embedding-dimensions:1024}")
    private Integer vectorDimensions;

    private static final String INDEX_NAME = "document_chunk";

    /**
     * 初始化索引（如果不存在则创建）
     */
    public void initIndex() throws IOException {
        if (!esClient.indices().exists(e -> e.index(INDEX_NAME)).value()) {
            esClient.indices().create(c -> c
                    .index(INDEX_NAME)
                    .mappings(m -> m
                            .properties("chunkId", p -> p.long_(l -> l))
                            .properties("documentId", p -> p.long_(l -> l))
                            .properties("knowledgeBaseId", p -> p.long_(l -> l))
                            .properties("documentName", p -> p.text(t -> t.analyzer("standard")))
                            .properties("content", p -> p.text(t -> t.analyzer("standard")))
                            .properties("vector", p -> p.denseVector(dv -> dv
                                    .dims(vectorDimensions)
                                    .index(true)
                                    .similarity(DenseVectorSimilarity.Cosine)
                                    // .indexOptions(io -> 
                                    //     // iohnsw(h -> h.m(16).efConstruction(100))
                                    //     io.m(16).efConstruction(100)
                                    // )
                            ))
                            .properties("chunkIndex", p -> p.integer(i -> i))
                            .properties("createTime", p -> p.long_(l -> l))
                    )
            );
            log.info("ES索引 {} 创建成功，向量维度：{}", INDEX_NAME, vectorDimensions);
        }
    }

    /**
     * 批量保存文档
     */
    public boolean bulkSaveDocuments(List<DocumentEs> documents) throws IOException {
        BulkRequest.Builder bulkBuilder = new BulkRequest.Builder();

        for (DocumentEs doc : documents) {
            bulkBuilder.operations(op -> op
                    .index(idx -> idx
                            .index(INDEX_NAME)
                            .id(doc.getId())
                            .document(doc)
                    )
            );
        }

        BulkResponse response = esClient.bulk(bulkBuilder.build());
        if (response.errors()) {
            log.error("批量写入ES失败: {}", response.errors());
            response.items().forEach(item -> {
                if (item.error() != null) {
                    log.error("文档 {} 写入失败: {}", item.id(), item.error().reason());
                }
            });
            return false;
        }
        return true;
    }

    /**
     * 向量相似度搜索
     */
    public List<DocumentEs> vectorSearch(Long knowledgeBaseId, List<Float> queryVector, int topN) throws IOException {
        // 转换为float数组
        // float[] vectorArray = new float[queryVector.size()];
        // for (int i = 0; i < queryVector.size(); i++) {
        //     vectorArray[i] = queryVector.get(i);
        // }

        SearchResponse<DocumentEs> response = esClient.search(s -> s
                        .index(INDEX_NAME)
                        // KNN搜索
                        .knn(KnnSearch.of(k -> k
                                .field("vector")
                                .queryVector(queryVector)
                                .k(topN)
                                .numCandidates(topN * 2)
                                // 过滤知识库ID
                                .filter(f -> f.term(t -> t.field("knowledgeBaseId").value(knowledgeBaseId)))
                        ))
                        .size(topN),
                DocumentEs.class
        );

        List<DocumentEs> results = new ArrayList<>();
        for (Hit<DocumentEs> hit : response.hits().hits()) {
            DocumentEs doc = hit.source();
            if (doc != null) {
                results.add(doc);
            }
        }
        return results;
    }

    /**
     * 根据文档ID删除所有关联的分片
     */
    public boolean deleteByDocumentId(Long documentId) throws IOException {
        esClient.deleteByQuery(d -> d
                .index(INDEX_NAME)
                .query(q -> q.term(t -> t.field("documentId").value(documentId)))
        );
        return true;
    }

    /**
     * 根据知识库ID删除所有关联的文档
     */
    public boolean deleteByKnowledgeBaseId(Long knowledgeBaseId) throws IOException {
        esClient.deleteByQuery(d -> d
                .index(INDEX_NAME)
                .query(q -> q.term(t -> t.field("knowledgeBaseId").value(knowledgeBaseId)))
        );
        return true;
    }
}