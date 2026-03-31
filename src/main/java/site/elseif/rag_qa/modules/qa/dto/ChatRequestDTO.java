package site.elseif.rag_qa.modules.qa.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 聊天请求DTO
 */
@Data
public class ChatRequestDTO {

    @NotNull(message = "知识库ID不能为空")
    private Long knowledgeBaseId;

    @NotBlank(message = "问题不能为空")
    private String question;

    /**
     * 会话ID，多轮对话使用
     */
    private String sessionId;

    /**
     * 使用的模型
     */
    private String model;

    /**
     * 是否流式输出
     */
    private Boolean stream = true;
}
