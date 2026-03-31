package site.elseif.rag_qa.modules.document.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 文档分片实体类
 */
@Data
@TableName("document_chunk")
public class DocumentChunk {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 文档ID
     */
    private Long documentId;

    /**
     * 知识库ID
     */
    private Long knowledgeBaseId;

    /**
     * 分片序号
     */
    private Integer chunkIndex;

    /**
     * 分片内容
     */
    private String content;

    /**
     * 分片起始位置
     */
    private Integer startPos;

    /**
     * 分片结束位置
     */
    private Integer endPos;

    /**
     * 向量数据，JSON格式存储
     */
    private String vector;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;
}
