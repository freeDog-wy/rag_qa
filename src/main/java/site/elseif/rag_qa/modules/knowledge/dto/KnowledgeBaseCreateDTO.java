package site.elseif.rag_qa.modules.knowledge.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 知识库创建DTO
 */
@Data
public class KnowledgeBaseCreateDTO {

    @NotBlank(message = "知识库名称不能为空")
    private String name;

    private String description;

    private String icon;

    /**
     * 是否公开：0-私有，1-公开
     */
    private Boolean isPublic;
}
