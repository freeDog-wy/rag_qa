package site.elseif.rag_qa.modules.qa.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import site.elseif.rag_qa.modules.qa.domain.ChatMessage;
import site.elseif.rag_qa.modules.qa.domain.ChatSession;
import site.elseif.rag_qa.modules.qa.dto.ChatSessionUpdateDTO;
import site.elseif.rag_qa.modules.qa.mapper.ChatMessageMapper;
import site.elseif.rag_qa.modules.qa.mapper.ChatSessionMapper;
import site.elseif.rag_qa.modules.qa.service.ChatSessionService;
import site.elseif.rag_qa.modules.qa.vo.ChatMessageVO;
import site.elseif.rag_qa.modules.qa.vo.ChatSessionVO;
import site.elseif.rag_qa.modules.qa.vo.ChatHistoryVO;
import site.elseif.rag_qa.modules.retrieval.vo.RetrievalResultVO;

import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 会话服务实现类
 */
@Slf4j
@Service
public class ChatSessionServiceImpl extends ServiceImpl<ChatSessionMapper, ChatSession> implements ChatSessionService {

    @Resource
    private ChatMessageMapper chatMessageMapper;

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Autowired
    @Qualifier("RedisObjectMapper")
    private ObjectMapper objectMapper;

    // Redis Key前缀
    private static final String SESSION_KEY_PREFIX = "chat:session:";
    private static final String HISTORY_KEY_PREFIX = "chat:history:";
    private static final String USER_SESSIONS_KEY_PREFIX = "chat:user:sessions:";

    // 过期时间
    private static final long SESSION_EXPIRE_DAYS = 7;
    private static final long HISTORY_EXPIRE_DAYS = 3;
    private static final long USER_SESSIONS_EXPIRE_HOURS = 1;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createSession(Long userId, Long knowledgeBaseId, String title, String model) {
        ChatSession session = new ChatSession();
        session.setUserId(userId);
        session.setKnowledgeBaseId(knowledgeBaseId);
        // 标题取前20字
        session.setTitle(StrUtil.sub(title, 0, 20));
        session.setModel(model);
        session.setIsActive(1);
        session.setLastMessageTime(LocalDateTime.now());
        session.setCreateTime(LocalDateTime.now());
        session.setUpdateTime(LocalDateTime.now());
        baseMapper.insert(session);

        // 清除用户会话列表缓存
        String userSessionsKey = USER_SESSIONS_KEY_PREFIX + userId + ":" + knowledgeBaseId;
        stringRedisTemplate.delete(userSessionsKey);

        return session.getId();
    }

    @Override
    public List<ChatSessionVO> listUserSessions(Long userId, Long knowledgeBaseId) {
        // 先查缓存
        String userSessionsKey = USER_SESSIONS_KEY_PREFIX + userId + ":" + (knowledgeBaseId != null ? knowledgeBaseId : "all");
        String cacheValue = stringRedisTemplate.opsForValue().get(userSessionsKey);
        if (StrUtil.isNotBlank(cacheValue)) {
            try {
                log.debug("缓存命中: {}", userSessionsKey);
                log.debug("缓存值: {}", cacheValue);
                return objectMapper.readValue(cacheValue, new TypeReference<List<ChatSessionVO>>() {});
            } catch (JsonProcessingException e) {
                log.error("解析用户会话列表缓存失败", e);
            }
        }

        // 缓存未命中，查数据库
        LambdaQueryWrapper<ChatSession> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(ChatSession::getUserId, userId);
        if (knowledgeBaseId != null) {
            queryWrapper.eq(ChatSession::getKnowledgeBaseId, knowledgeBaseId);
        }
        queryWrapper.eq(ChatSession::getDeleted, 0);
        queryWrapper.orderByDesc(ChatSession::getLastMessageTime);
        List<ChatSession> sessions = baseMapper.selectList(queryWrapper);

        // 转换为VO
        List<ChatSessionVO> voList = sessions.stream().map(session -> {
            ChatSessionVO vo = new ChatSessionVO();
            BeanUtil.copyProperties(session, vo);
            vo.setId(session.getId().toString());
            vo.setKnowledgeBaseId(session.getKnowledgeBaseId().toString());
            return vo;
        }).collect(Collectors.toList());

        // 写入缓存
        try {
            stringRedisTemplate.opsForValue().set(userSessionsKey, objectMapper.writeValueAsString(voList),
                    USER_SESSIONS_EXPIRE_HOURS, TimeUnit.HOURS);
        } catch (JsonProcessingException e) {
            log.error("写入用户会话列表缓存失败", e);
        }

        return voList;
    }

    @Override
    public ChatSessionVO getSessionDetail(Long sessionId, Long userId) {
        // 权限校验
        checkSessionPermission(sessionId, userId);

        // 先查缓存
        String sessionKey = SESSION_KEY_PREFIX + sessionId;
        String cacheValue = stringRedisTemplate.opsForValue().get(sessionKey);
        if (StrUtil.isNotBlank(cacheValue)) {
            try {
                return objectMapper.readValue(cacheValue, ChatSessionVO.class);
            } catch (JsonProcessingException e) {
                log.error("解析会话信息缓存失败", e);
            }
        }

        // 缓存未命中，查数据库
        ChatSession session = baseMapper.selectById(sessionId);
        if (session == null || session.getDeleted() == 1) {
            throw new RuntimeException("会话不存在");
        }

        // 转换为VO
        ChatSessionVO vo = new ChatSessionVO();
        BeanUtil.copyProperties(session, vo);
        vo.setId(session.getId().toString());
        vo.setKnowledgeBaseId(session.getKnowledgeBaseId().toString());

        // 写入缓存
        try {
            stringRedisTemplate.opsForValue().set(sessionKey, objectMapper.writeValueAsString(vo),
                    SESSION_EXPIRE_DAYS, TimeUnit.DAYS);
        } catch (JsonProcessingException e) {
            log.error("写入会话信息缓存失败", e);
        }

        return vo;
    }

    @Override
    public ChatHistoryVO getSessionHistory(Long sessionId, Long userId) {
        // 权限校验
        checkSessionPermission(sessionId, userId);

        // 先查缓存
        String historyKey = HISTORY_KEY_PREFIX + sessionId;
        String cacheValue = stringRedisTemplate.opsForValue().get(historyKey);
        List<ChatMessageVO> messageVOList = null;
        if (StrUtil.isNotBlank(cacheValue)) {
            try {
                messageVOList = objectMapper.readValue(cacheValue, new TypeReference<List<ChatMessageVO>>() {});
            } catch (JsonProcessingException e) {
                log.error("解析会话历史缓存失败", e);
            }
        }

        if (CollUtil.isEmpty(messageVOList)) {
            // 缓存未命中，查数据库
            LambdaQueryWrapper<ChatMessage> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.eq(ChatMessage::getSessionId, sessionId);
            queryWrapper.orderByAsc(ChatMessage::getCreateTime);
            List<ChatMessage> messages = chatMessageMapper.selectList(queryWrapper);

            // 转换为VO
            messageVOList = messages.stream().map(msg -> {
                ChatMessageVO vo = new ChatMessageVO();
                BeanUtil.copyProperties(msg, vo);
                vo.setId(msg.getId().toString());
                // 解析引用资料
                if (StrUtil.isNotBlank(msg.getDocReferences())) {
                    try {
                        List<RetrievalResultVO> references = objectMapper.readValue(msg.getDocReferences(),
                                new TypeReference<List<RetrievalResultVO>>() {});
                        vo.setReferences(references);
                    } catch (JsonProcessingException e) {
                        log.error("解析引用资料失败", e);
                    }
                }
                return vo;
            }).collect(Collectors.toList());

            // 写入缓存
            try {
                stringRedisTemplate.opsForValue().set(historyKey, objectMapper.writeValueAsString(messageVOList),
                        HISTORY_EXPIRE_DAYS, TimeUnit.DAYS);
            } catch (JsonProcessingException e) {
                log.error("写入会话历史缓存失败", e);
            }
        }

        ChatHistoryVO historyVO = new ChatHistoryVO();
        historyVO.setSession(getSessionDetail(sessionId, userId));
        historyVO.setMessages(messageVOList);

        return historyVO;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateSessionTitle(ChatSessionUpdateDTO updateDTO, Long userId) {
        Long sessionId = updateDTO.getSessionId();
        // 权限校验
        checkSessionPermission(sessionId, userId);

        ChatSession session = baseMapper.selectById(sessionId);
        session.setTitle(StrUtil.sub(updateDTO.getTitle(), 0, 20));
        session.setUpdateTime(LocalDateTime.now());
        baseMapper.updateById(session);

        // 清除相关缓存
        String sessionKey = SESSION_KEY_PREFIX + sessionId;
        stringRedisTemplate.delete(sessionKey);
        String userSessionsKey = USER_SESSIONS_KEY_PREFIX + userId + ":" + session.getKnowledgeBaseId();
        stringRedisTemplate.delete(userSessionsKey);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteSession(Long sessionId, Long userId) {
        // 权限校验
        checkSessionPermission(sessionId, userId);
        log.debug("删除会话ID: {}", sessionId);
        ChatSession session = baseMapper.selectById(sessionId);
        // session.setDeleted(1);
        session.setUpdateTime(LocalDateTime.now());
        // baseMapper.updateById(session);
        baseMapper.deleteById(session);

        // 清除相关缓存
        String sessionKey = SESSION_KEY_PREFIX + sessionId;
        stringRedisTemplate.delete(sessionKey);
        String historyKey = HISTORY_KEY_PREFIX + sessionId;
        stringRedisTemplate.delete(historyKey);
        String userSessionsKey = USER_SESSIONS_KEY_PREFIX + userId + ":" + session.getKnowledgeBaseId();
        stringRedisTemplate.delete(userSessionsKey);
    }

    @Override
    public boolean checkSessionPermission(Long sessionId, Long userId) {
        ChatSession session = baseMapper.selectById(sessionId);
        if (session == null || session.getDeleted() == 1) {
            throw new RuntimeException("会话不存在");
        }
        if (!session.getUserId().equals(userId)) {
            throw new RuntimeException("无权限访问该会话");
        }
        return true;
    }
}