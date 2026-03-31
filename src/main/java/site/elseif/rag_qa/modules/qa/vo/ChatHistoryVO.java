package site.elseif.rag_qa.modules.qa.vo;

import lombok.Data;

import java.util.List;

/**
 * 聊天历史VO
 */
@Data
public class ChatHistoryVO {

    /**
     * 会话信息
     */
    private ChatSessionVO session;

    /**
     * 消息列表
     */
    private List<ChatMessageVO> messages;
}