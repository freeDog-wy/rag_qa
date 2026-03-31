package site.elseif.rag_qa.modules.qa.controller;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import site.elseif.rag_qa.common.domain.R;
import site.elseif.rag_qa.common.utils.SecurityUtils;
import site.elseif.rag_qa.modules.qa.dto.ChatSessionUpdateDTO;
import site.elseif.rag_qa.modules.qa.service.ChatSessionService;
import site.elseif.rag_qa.modules.qa.vo.ChatSessionVO;
import site.elseif.rag_qa.modules.qa.vo.ChatHistoryVO;

import java.util.List;

/**
 * 会话管理控制器
 */
@RestController
@RequestMapping("/chat/session")
public class ChatSessionController {

    private final ChatSessionService chatSessionService;

    public ChatSessionController(ChatSessionService chatSessionService) {
        this.chatSessionService = chatSessionService;
    }

    /**
     * 获取用户的会话列表
     *
     * @param knowledgeBaseId 知识库ID（可选）
     * @return 会话列表
     */
    @GetMapping("/list")
    public R<List<ChatSessionVO>> listUserSessions(@RequestParam(required = false) Long knowledgeBaseId) {
        Long userId = SecurityUtils.getCurrentUserId();
        List<ChatSessionVO> sessions = chatSessionService.listUserSessions(userId, knowledgeBaseId);
        return R.ok(sessions);
    }

    /**
     * 获取会话历史消息
     *
     * @param sessionId 会话ID
     * @return 聊天历史
     */
    @GetMapping("/{sessionId}/history")
    public R<ChatHistoryVO> getSessionHistory(@PathVariable Long sessionId) {
        Long userId = SecurityUtils.getCurrentUserId();
        ChatHistoryVO history = chatSessionService.getSessionHistory(sessionId, userId);
        return R.ok(history);
    }

    /**
     * 更新会话标题
     *
     * @param updateDTO 更新参数
     * @return 操作结果
     */
    @PutMapping
    public R<Void> updateSessionTitle(@Valid @RequestBody ChatSessionUpdateDTO updateDTO) {
        Long userId = SecurityUtils.getCurrentUserId();
        chatSessionService.updateSessionTitle(updateDTO, userId);
        return R.ok();
    }

    /**
     * 删除会话
     *
     * @param sessionId 会话ID
     * @return 操作结果
     */
    @DeleteMapping("/{sessionId}")
    public R<Void> deleteSession(@PathVariable Long sessionId) {
        Long userId = SecurityUtils.getCurrentUserId();
        chatSessionService.deleteSession(sessionId, userId);
        return R.ok();
    }
}