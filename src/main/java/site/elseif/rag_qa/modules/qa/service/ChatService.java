package site.elseif.rag_qa.modules.qa.service;

import reactor.core.publisher.Flux;
import site.elseif.rag_qa.modules.qa.dto.ChatRequestDTO;
import site.elseif.rag_qa.modules.qa.vo.ChatResponseVO;
import site.elseif.rag_qa.modules.retrieval.vo.RetrievalResultVO;

import java.util.List;

/**
 * 聊天服务接口
 */
public interface ChatService {

    /**
     * 流式聊天
     */
    Flux<ChatResponseVO> streamChat(ChatRequestDTO request, Long userId);

    /**
     * 非流式聊天
     */
    ChatResponseVO chat(ChatRequestDTO request);

    /**
     * 构建提示词
     */
    String buildPrompt(String question, List<RetrievalResultVO> references);

    /**
     * 中断流式响应
     * @param taskId 任务ID
     */
    void stopStream(String taskId);
}
