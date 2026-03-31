package site.elseif.rag_qa.modules.qa.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 会话更新DTO
 */
@Data
public class ChatSessionUpdateDTO {

    /**
     * 会话ID
     */
    @NotNull(message = "会话ID不能为空")
    private Long sessionId;

    /**
     * 会话标题
     */
    @NotBlank(message = "会话标题不能为空")
    private String title;
}