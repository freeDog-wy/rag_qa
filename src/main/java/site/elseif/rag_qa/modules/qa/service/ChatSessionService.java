package site.elseif.rag_qa.modules.qa.service;

import com.baomidou.mybatisplus.extension.service.IService;
import site.elseif.rag_qa.modules.qa.domain.ChatSession;
import site.elseif.rag_qa.modules.qa.dto.ChatSessionUpdateDTO;
import site.elseif.rag_qa.modules.qa.vo.ChatSessionVO;
import site.elseif.rag_qa.modules.qa.vo.ChatHistoryVO;

import java.util.List;

/**
 * 会话服务接口
 */
public interface ChatSessionService extends IService<ChatSession> {

    /**
     * 创建新会话
     *
     * @param userId          用户ID
     * @param knowledgeBaseId 知识库ID
     * @param title           会话标题
     * @param model           使用的模型
     * @return 会话ID
     */
    Long createSession(Long userId, Long knowledgeBaseId, String title, String model);

    /**
     * 获取用户的会话列表
     *
     * @param userId          用户ID
     * @param knowledgeBaseId 知识库ID（可选，为空则查询所有知识库的会话）
     * @return 会话列表
     */
    List<ChatSessionVO> listUserSessions(Long userId, Long knowledgeBaseId);

    /**
     * 获取会话详情
     *
     * @param sessionId 会话ID
     * @param userId    用户ID（用于权限校验）
     * @return 会话详情
     */
    ChatSessionVO getSessionDetail(Long sessionId, Long userId);

    /**
     * 获取会话历史消息
     *
     * @param sessionId 会话ID
     * @param userId    用户ID（用于权限校验）
     * @return 聊天历史
     */
    ChatHistoryVO getSessionHistory(Long sessionId, Long userId);

    /**
     * 更新会话标题
     *
     * @param updateDTO 更新参数
     * @param userId    用户ID（用于权限校验）
     */
    void updateSessionTitle(ChatSessionUpdateDTO updateDTO, Long userId);

    /**
     * 删除会话
     *
     * @param sessionId 会话ID
     * @param userId    用户ID（用于权限校验）
     */
    void deleteSession(Long sessionId, Long userId);

    /**
     * 校验用户是否有权限访问会话
     *
     * @param sessionId 会话ID
     * @param userId    用户ID
     * @return 是否有权限
     */
    boolean checkSessionPermission(Long sessionId, Long userId);
}