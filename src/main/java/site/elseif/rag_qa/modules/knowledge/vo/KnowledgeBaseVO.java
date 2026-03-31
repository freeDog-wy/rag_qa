package site.elseif.rag_qa.modules.knowledge.vo;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 知识库返回VO
 */
@Data
public class KnowledgeBaseVO {

    private String id;

    private String name;

    private String description;

    private String icon;

    private Integer isPublic;

    private String ownerId;

    private String ownerName;

    private Integer status;

    private String embeddingModel;

    private Integer retrieveTopN;

    private Integer rerankTopN;

    private Double minScore;

    private Integer enableRerank;

    private String llmModel;

    private Integer role;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
