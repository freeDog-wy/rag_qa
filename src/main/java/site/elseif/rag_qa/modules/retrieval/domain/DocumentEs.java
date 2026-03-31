package site.elseif.rag_qa.modules.retrieval.domain;

import lombok.Data;

import java.util.List;

/**
 * ES文档实体类
 */
@Data
public class DocumentEs {

    /**
     * 文档ID
     */
    private String id;

    /**
     * 分片ID
     */
    private Long chunkId;

    /**
     * 文档ID
     */
    private Long documentId;

    /**
     * 知识库ID
     */
    private Long knowledgeBaseId;

    /**
     * 文档名称
     */
    private String documentName;

    /**
     * 分片内容
     */
    private String content;

    /**
     * 向量
     */
    private Float[] vector;

    /**
     * 分片序号
     */
    private Integer chunkIndex;

    /**
     * 创建时间
     */
    private Long createTime;
}
