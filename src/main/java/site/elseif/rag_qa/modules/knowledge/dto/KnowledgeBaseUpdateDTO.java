package site.elseif.rag_qa.modules.knowledge.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 知识库更新DTO
 */
@Data
public class KnowledgeBaseUpdateDTO {

    @NotNull(message = "知识库ID不能为空")
    private Long id;

    @NotBlank(message = "知识库名称不能为空")
    private String name;

    private String description;

    private String icon;

    /**
     * 是否公开：0-私有，1-公开
     */
    private Integer isPublic;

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
}
