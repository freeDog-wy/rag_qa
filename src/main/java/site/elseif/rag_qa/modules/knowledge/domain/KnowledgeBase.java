package site.elseif.rag_qa.modules.knowledge.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 知识库实体类
 */
@Data
@TableName("knowledge_base")
public class KnowledgeBase {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 知识库名称
     */
    private String name;

    /**
     * 知识库描述
     */
    private String description;

    /**
     * 图标
     */
    private String icon;

    /**
     * 是否公开：0-私有，1-公开
     */
    private Integer isPublic;

    /**
     * 所有者ID
     */
    private Long ownerId;

    /**
     * 状态：0-禁用，1-正常
     */
    private Integer status;

    /**
     * 向量模型
     */
    private String embeddingModel;

    /**
     * 检索Top N
     */
    private Integer retrieveTopN;

    /**
     * 重排序Top N
     */
    private Integer rerankTopN;

    /**
     * 最小相关度分数
     */
    private Double minScore;

    /**
     * 是否启用重排序
     */
    private Integer enableRerank;

    /**
     * LLM模型
     */
    private String llmModel;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;

    /**
     * 逻辑删除
     */
    private Integer deleted;
}
