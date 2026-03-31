package site.elseif.rag_qa.modules.qa.vo;

import lombok.Data;
import site.elseif.rag_qa.modules.retrieval.vo.RetrievalResultVO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 聊天消息VO
 */
@Data
public class ChatMessageVO {

    /**
     * 消息ID
     */
    private String id;

    /**
     * 角色：user-用户，assistant-助手
     */
    private String role;

    /**
     * 消息内容
     */
    private String content;

    /**
     * 引用的参考资料
     */
    private List<RetrievalResultVO> references;

    /**
     * 使用的模型
     */
    private String model;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;
}