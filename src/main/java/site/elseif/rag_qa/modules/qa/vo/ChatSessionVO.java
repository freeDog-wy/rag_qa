package site.elseif.rag_qa.modules.qa.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 会话VO
 */
@Data
public class ChatSessionVO {

    /**
     * 会话ID
     */
    private String id;

    /**
     * 知识库ID
     */
    private String knowledgeBaseId;

    /**
     * 会话标题
     */
    private String title;

    /**
     * 使用的模型
     */
    private String model;

    /**
     * 是否活跃
     */
    private Integer isActive;

    /**
     * 最后消息时间
     */
    private LocalDateTime lastMessageTime;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;
}