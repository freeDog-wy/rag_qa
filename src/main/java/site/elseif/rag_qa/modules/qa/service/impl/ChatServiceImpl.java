package site.elseif.rag_qa.modules.qa.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.redis.core.StringRedisTemplate;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;
import site.elseif.rag_qa.common.service.LLMService;
import site.elseif.rag_qa.common.utils.SecurityUtils;
import site.elseif.rag_qa.modules.knowledge.service.KnowledgeBaseService;
import site.elseif.rag_qa.modules.qa.domain.ChatMessage;
import site.elseif.rag_qa.modules.qa.domain.ChatSession;
import site.elseif.rag_qa.modules.qa.dto.ChatRequestDTO;
import site.elseif.rag_qa.modules.qa.mapper.ChatMessageMapper;
import site.elseif.rag_qa.modules.qa.service.ChatService;
import site.elseif.rag_qa.modules.qa.service.ChatSessionService;
import site.elseif.rag_qa.modules.qa.vo.ChatResponseVO;
import site.elseif.rag_qa.modules.retrieval.service.RetrievalService;
import site.elseif.rag_qa.modules.retrieval.vo.RetrievalResultVO;

import jakarta.annotation.Resource;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 聊天服务实现类
 */
@Slf4j
@Service
public class ChatServiceImpl implements ChatService {

    private final RetrievalService retrievalService;
    private final KnowledgeBaseService knowledgeBaseService;
    private final LLMService llmService;

    @Resource
    private ChatSessionService chatSessionService;

    @Resource
    private ChatMessageMapper chatMessageMapper;

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Resource
    private ObjectMapper objectMapper;

    /**
     * 流式任务注册表：taskId -> Sinks.Many<Void>
     * 用于管理进行中的流式响应，支持用户中断
     */
    private final Map<String, Sinks.Many<Void>> streamRegistry = new ConcurrentHashMap<>();

    /**
     * 系统提示词
     */
    private static final String SYSTEM_PROMPT = "你是一个专业的知识库问答助手，你的回答必须严格基于我提供的参考资料，不能编造任何信息。\n" +
            "如果参考资料中没有相关信息，你应该直接回答\"抱歉，知识库中没有相关信息，无法回答您的问题。\"\n" +
            "回答要求：\n" +
            "1. 准确：所有回答内容必须完全来自提供的参考资料，禁止编造\n" +
            "2. 清晰：回答逻辑清晰，语言通顺\n" +
            "3. 客观：不添加主观判断，只陈述参考资料中的事实\n" +
            "4. 引用：回答结尾需要标注引用来源的文档名称，格式为：\n" +
            "---\n" +
            "引用来源：\n" +
            "[1] 《文档名称》\n" +
            "[2] 《文档名称》\n" +
            "只引用实际使用到的参考资料，不要重复引用相同文档。";

    /**
     * 聊天历史缓存前缀
     */
    private static final String HISTORY_KEY_PREFIX = "chat:history:";

    /**
     * 最多保留的历史对话轮数
     */
    private static final int MAX_HISTORY_ROUNDS = 5;

    public ChatServiceImpl(RetrievalService retrievalService, KnowledgeBaseService knowledgeBaseService, LLMService llmService) {
        this.retrievalService = retrievalService;
        this.knowledgeBaseService = knowledgeBaseService;
        this.llmService = llmService;
    }

    @Override
    public Flux<ChatResponseVO> streamChat(ChatRequestDTO request, Long userId) {
        // 生成任务ID
        String taskId = UUID.randomUUID().toString();

        // 创建中断信号 Sink
        Sinks.Many<Void> stopSignal = Sinks.many().multicast().onBackpressureBuffer();
        streamRegistry.put(taskId, stopSignal);

        // 检查权限
        if (!knowledgeBaseService.checkPermission(request.getKnowledgeBaseId(), userId, 4)) {
            streamRegistry.remove(taskId);
            return Flux.error(new RuntimeException("没有权限访问该知识库"));
        }

        Long sessionId = null;
        // 处理会话
        if (StrUtil.isNotBlank(request.getSessionId())) {
            try {
                sessionId = Long.parseLong(request.getSessionId());
                // 校验会话权限
                chatSessionService.checkSessionPermission(sessionId, userId);
            } catch (NumberFormatException e) {
                streamRegistry.remove(taskId);
                return Flux.error(new RuntimeException("无效的会话ID"));
            }
        } else {
            // 创建新会话，标题取问题前20字
            sessionId = chatSessionService.createSession(userId, request.getKnowledgeBaseId(),
                    StrUtil.sub(request.getQuestion(), 0, 20), request.getModel());
            log.debug("新会话ID: {}", sessionId);
        }

        // 获取历史消息（最近MAX_HISTORY_ROUNDS轮）
        List<ChatMessage> history = getRecentHistory(sessionId, MAX_HISTORY_ROUNDS);

        // 检索相关文档
        List<RetrievalResultVO> references = retrievalService.retrieve(request.getQuestion(), request.getKnowledgeBaseId());
        if (references.isEmpty()) {
            // 保存用户问题和空回答
            saveMessage(sessionId, userId, "user", request.getQuestion(), null, request.getModel(), 0, 0, 0, 0L);
            saveMessage(sessionId, userId, "assistant", "抱歉，知识库中没有相关信息，无法回答您的问题。", null, request.getModel(), 0, 0, 0, 0L);
            // 更新会话最后消息时间
            updateSessionLastMessageTime(sessionId);
            streamRegistry.remove(taskId);
            return Flux.just(new ChatResponseVO(taskId, "抱歉，知识库中没有相关信息，无法回答您的问题。", null, true));
        }

        // 构建带历史上下文的提示词
        String userPrompt = buildPromptWithHistory(request.getQuestion(), references, history);

        // 保存用户问题
        ChatMessage userMessage = saveMessage(sessionId, userId, "user", request.getQuestion(), references, request.getModel(), 0, 0, 0, 0L);

        // 记录开始时间
        long startTime = System.currentTimeMillis();

        // 流式调用LLM
        final Long finalSessionId = sessionId;
        final String finalModel = request.getModel();
        final List<RetrievalResultVO> finalReferences = references;
        final StringBuilder fullAnswer = new StringBuilder();

        // 第一个事件：发送 taskId
        Flux<ChatResponseVO> taskIdEvent = Flux.just(new ChatResponseVO(taskId, "", null, false));

        // 主数据流：LLM 输出
        Flux<ChatResponseVO> contentStream = llmService.streamChat(SYSTEM_PROMPT, userPrompt, request.getModel())
                .doOnNext(content -> fullAnswer.append(content))
                .map(content -> new ChatResponseVO(taskId, content, null, false))
                .takeUntilOther(stopSignal.asFlux())
                .concatWith(Mono.just(new ChatResponseVO(taskId, "", references, true)))
                .doOnComplete(() -> {
                    // 流式结束后，保存助手回答
                    long latency = System.currentTimeMillis() - startTime;
                    saveMessage(finalSessionId, userId, "assistant", fullAnswer.toString(), finalReferences, finalModel, 0, 0, 0, latency);
                    // 更新会话最后消息时间
                    updateSessionLastMessageTime(finalSessionId);
                    // 清除历史缓存
                    clearHistoryCache(finalSessionId);
                    // 清理注册表
                    streamRegistry.remove(taskId);
                })
                .doOnCancel(() -> {
                    // 用户中断时，保存已生成的部分回答
                    log.info("流式响应被中断，taskId: {}, 已生成内容长度: {}", taskId, fullAnswer.length());
                    long latency = System.currentTimeMillis() - startTime;
                    if (fullAnswer.length() > 0) {
                        saveMessage(finalSessionId, userId, "assistant", fullAnswer.toString() + "\n\n[回答已被用户中断]", finalReferences, finalModel, 0, 0, 0, latency);
                    }
                    updateSessionLastMessageTime(finalSessionId);
                    clearHistoryCache(finalSessionId);
                    streamRegistry.remove(taskId);
                });

        return Flux.concat(taskIdEvent, contentStream);
    }

    @Override
    public void stopStream(String taskId) {
        Sinks.Many<Void> sink = streamRegistry.remove(taskId);
        if (sink != null) {
            log.info("触发流式中断，taskId: {}", taskId);
            // sink.tryEmitEmpty();
            sink.tryEmitComplete();
        }
    }

    @Override
    public ChatResponseVO chat(ChatRequestDTO request) {
        Long userId = SecurityUtils.getCurrentUserId();
        // 检查权限
        if (!knowledgeBaseService.checkPermission(request.getKnowledgeBaseId(), userId, 4)) {
            throw new RuntimeException("没有权限访问该知识库");
        }

        Long sessionId = null;
        // 处理会话
        if (StrUtil.isNotBlank(request.getSessionId())) {
            try {
                sessionId = Long.parseLong(request.getSessionId());
                // 校验会话权限
                chatSessionService.checkSessionPermission(sessionId, userId);
            } catch (NumberFormatException e) {
                throw new RuntimeException("无效的会话ID");
            }
        } else {
            // 创建新会话，标题取问题前20字
            sessionId = chatSessionService.createSession(userId, request.getKnowledgeBaseId(),
                    StrUtil.sub(request.getQuestion(), 0, 20), request.getModel());
        }

        // 获取历史消息（最近MAX_HISTORY_ROUNDS轮）
        List<ChatMessage> history = getRecentHistory(sessionId, MAX_HISTORY_ROUNDS);

        // 检索相关文档
        List<RetrievalResultVO> references = retrievalService.retrieve(request.getQuestion(), request.getKnowledgeBaseId());
        if (references.isEmpty()) {
            // 保存用户问题和空回答
            saveMessage(sessionId, userId, "user", request.getQuestion(), null, request.getModel(), 0, 0, 0, 0L);
            saveMessage(sessionId, userId, "assistant", "抱歉，知识库中没有相关信息，无法回答您的问题。", null, request.getModel(), 0, 0, 0, 0L);
            // 更新会话最后消息时间
            updateSessionLastMessageTime(sessionId);
            // 清除历史缓存
            clearHistoryCache(sessionId);
            return new ChatResponseVO("0", "抱歉，知识库中没有相关信息，无法回答您的问题。", null, true);
        }

        // 构建带历史上下文的提示词
        String userPrompt = buildPromptWithHistory(request.getQuestion(), references, history);

        // 保存用户问题
        saveMessage(sessionId, userId, "user", request.getQuestion(), references, request.getModel(), 0, 0, 0, 0L);

        // 记录开始时间
        long startTime = System.currentTimeMillis();

        // 调用LLM
        String answer = llmService.chat(SYSTEM_PROMPT, userPrompt, request.getModel());

        // 计算耗时
        long latency = System.currentTimeMillis() - startTime;

        // 保存助手回答
        saveMessage(sessionId, userId, "assistant", answer, references, request.getModel(), 0, 0, 0, latency);

        // 更新会话最后消息时间
        updateSessionLastMessageTime(sessionId);

        // 清除历史缓存
        clearHistoryCache(sessionId);

        return new ChatResponseVO("0", answer, references, true);
    }

    @Override
    public String buildPrompt(String question, List<RetrievalResultVO> references) {
        return buildPromptWithHistory(question, references, null);
    }

    /**
     * 构建带历史上下文的提示词
     */
    public String buildPromptWithHistory(String question, List<RetrievalResultVO> references, List<ChatMessage> history) {
        StringBuilder sb = new StringBuilder();

        // 添加历史对话
        if (CollUtil.isNotEmpty(history)) {
            sb.append("历史对话：\n");
            for (ChatMessage msg : history) {
                sb.append(msg.getRole()).append(": ").append(msg.getContent()).append("\n");
            }
            sb.append("\n");
        }

        // 添加参考资料
        sb.append("参考资料：\n");
        for (int i = 0; i < references.size(); i++) {
            RetrievalResultVO ref = references.get(i);
            sb.append("[").append(i + 1).append("] 《").append(ref.getDocumentName()).append("》：\n");
            sb.append(ref.getContent()).append("\n\n");
        }

        // 添加当前问题
        sb.append("用户当前问题：").append(question).append("\n");
        sb.append("请基于上述参考资料和历史对话回答用户的问题，回答中不要提及参考资料的编号，只在结尾标注引用来源。");

        return sb.toString();
    }

    /**
     * 获取最近N轮历史消息
     */
    private List<ChatMessage> getRecentHistory(Long sessionId, int rounds) {
        LambdaQueryWrapper<ChatMessage> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(ChatMessage::getSessionId, sessionId);
        queryWrapper.orderByDesc(ChatMessage::getCreateTime);
        // 每轮对话有2条消息（user和assistant），所以取2*rounds条
        queryWrapper.last("limit " + 2 * rounds);
        List<ChatMessage> messages = chatMessageMapper.selectList(queryWrapper);
        // 反转顺序，按时间正序排列
        CollUtil.reverse(messages);
        return messages;
    }

    /**
     * 保存聊天消息
     */
    private ChatMessage saveMessage(Long sessionId, Long userId, String role, String content,
                                    List<RetrievalResultVO> references, String model,
                                    Integer promptTokens, Integer completionTokens, Integer totalTokens, Long latency) {
        ChatMessage message = new ChatMessage();
        message.setSessionId(sessionId);
        message.setUserId(userId);
        message.setRole(role);
        message.setContent(content);
        // 序列化引用资料
        if (CollUtil.isNotEmpty(references)) {
            try {
                message.setDocReferences(objectMapper.writeValueAsString(references));
            } catch (JsonProcessingException e) {
                log.error("序列化引用资料失败", e);
            }
        }
        message.setModel(model);
        message.setPromptTokens(promptTokens);
        message.setCompletionTokens(completionTokens);
        message.setTotalTokens(totalTokens);
        message.setLatency(latency);
        message.setCreateTime(LocalDateTime.now());
        chatMessageMapper.insert(message);
        return message;
    }

    /**
     * 更新会话最后消息时间
     */
    private void updateSessionLastMessageTime(Long sessionId) {
        ChatSession session = new ChatSession();
        session.setId(sessionId);
        session.setLastMessageTime(LocalDateTime.now());
        session.setUpdateTime(LocalDateTime.now());
        chatSessionService.updateById(session);
        // 清除会话缓存
        String sessionKey = "chat:session:" + sessionId;
        stringRedisTemplate.delete(sessionKey);
    }

    /**
     * 清除会话历史缓存
     */
    private void clearHistoryCache(Long sessionId) {
        String historyKey = HISTORY_KEY_PREFIX + sessionId;
        stringRedisTemplate.delete(historyKey);
    }
}
