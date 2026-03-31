package site.elseif.rag_qa.modules.document.vo;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 文档返回VO
 */
@Data
public class DocumentVO {

    private String id;

    private String knowledgeBaseId;

    private String name;

    private String originalName;

    private String fileType;

    private Long fileSize;

    private Integer status;

    private String errorMsg;

    private Integer chunkCount;

    private String tags;

    private String description;

    private String createByName;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
