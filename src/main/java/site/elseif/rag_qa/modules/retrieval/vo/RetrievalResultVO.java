package site.elseif.rag_qa.modules.retrieval.vo;

import lombok.Data;

/**
 * 检索结果VO
 */
@Data
public class RetrievalResultVO {

    /**
     * 分片ID
     */
    private Long chunkId;

    /**
     * 文档ID
     */
    private Long documentId;

    /**
     * 文档名称
     */
    private String documentName;

    /**
     * 分片内容
     */
    private String content;

    /**
     * 相关度分数
     */
    private Double score;
}
