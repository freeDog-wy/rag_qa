package site.elseif.rag_qa.modules.qa.controller;

import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import site.elseif.rag_qa.common.domain.R;
import site.elseif.rag_qa.common.utils.SecurityUtils;
import site.elseif.rag_qa.modules.qa.dto.ChatRequestDTO;
import site.elseif.rag_qa.modules.qa.service.ChatService;
import site.elseif.rag_qa.modules.qa.vo.ChatResponseVO;

/**
 * 聊天控制器
 */
@RestController
@RequestMapping("/chat")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    /**
     * 流式聊天（SSE）
     */
    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ChatResponseVO> streamChat(@Valid @RequestBody ChatRequestDTO request) {
        Long userId = SecurityUtils.getCurrentUserId();
        return chatService.streamChat(request, userId);
    }

    /**
     * 非流式聊天
     */
    @PostMapping
    public R<ChatResponseVO> chat(@Valid @RequestBody ChatRequestDTO request) {
        ChatResponseVO response = chatService.chat(request);
        return R.ok(response);
    }

    /**
     * 中断流式响应
     */
    @PostMapping("/stop")
    public R<Void> stopStream(@RequestBody StopRequest request) {
        chatService.stopStream(request.getTaskId());
        return R.ok();
    }

    /**
     * 停止请求 DTO
     */
    public static class StopRequest {
        private String taskId;

        public String getTaskId() {
            return taskId;
        }

        public void setTaskId(String taskId) {
            this.taskId = taskId;
        }
    }
}
