package site.elseif.rag_qa.modules.knowledge.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import site.elseif.rag_qa.modules.knowledge.domain.KnowledgeBase;
import site.elseif.rag_qa.modules.knowledge.domain.KnowledgeBaseMember;
import site.elseif.rag_qa.modules.knowledge.dto.KnowledgeBaseCreateDTO;
import site.elseif.rag_qa.modules.knowledge.dto.KnowledgeBaseUpdateDTO;
import site.elseif.rag_qa.modules.knowledge.mapper.KnowledgeBaseMapper;
import site.elseif.rag_qa.modules.knowledge.mapper.KnowledgeBaseMemberMapper;
import site.elseif.rag_qa.modules.knowledge.service.KnowledgeBaseService;
import site.elseif.rag_qa.modules.knowledge.vo.KnowledgeBaseVO;
import site.elseif.rag_qa.modules.user.domain.User;
import site.elseif.rag_qa.modules.user.mapper.UserMapper;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 知识库服务实现类
 */
@Service
public class KnowledgeBaseServiceImpl extends ServiceImpl<KnowledgeBaseMapper, KnowledgeBase> implements KnowledgeBaseService {

    private final KnowledgeBaseMemberMapper memberMapper;
    private final UserMapper userMapper;

    @Value("${zhipu.embedding-model}")
    private String defaultEmbeddingModel;

    @Value("${zhipu.chat-model}")
    private String defaultLlmModel;

    @Value("${retrieval.vector-top-n}")
    private Integer defaultRetrieveTopN;

    @Value("${retrieval.rerank-top-n}")
    private Integer defaultRerankTopN;

    @Value("${retrieval.min-score}")
    private Double defaultMinScore;

    public KnowledgeBaseServiceImpl(KnowledgeBaseMemberMapper memberMapper, UserMapper userMapper) {
        this.memberMapper = memberMapper;
        this.userMapper = userMapper;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void create(KnowledgeBaseCreateDTO createDTO, Long userId) {
        // 创建知识库
        KnowledgeBase knowledgeBase = new KnowledgeBase();
        BeanUtils.copyProperties(createDTO, knowledgeBase);
        knowledgeBase.setOwnerId(userId);
        knowledgeBase.setStatus(1);
        knowledgeBase.setEmbeddingModel(defaultEmbeddingModel);
        knowledgeBase.setLlmModel(defaultLlmModel);
        knowledgeBase.setRetrieveTopN(defaultRetrieveTopN);
        knowledgeBase.setRerankTopN(defaultRerankTopN);
        knowledgeBase.setMinScore(defaultMinScore);
        knowledgeBase.setEnableRerank(1);
        knowledgeBase.setCreateTime(LocalDateTime.now());
        knowledgeBase.setUpdateTime(LocalDateTime.now());
        baseMapper.insert(knowledgeBase);

        // 添加所有者到成员表
        KnowledgeBaseMember member = new KnowledgeBaseMember();
        member.setKnowledgeBaseId(knowledgeBase.getId());
        member.setUserId(userId);
        member.setRole(1); // 所有者
        member.setCreateTime(LocalDateTime.now());
        memberMapper.insert(member);
    }

    @Override
    public void update(KnowledgeBaseUpdateDTO updateDTO, Long userId) {
        // 检查权限，需要所有者或管理员权限
        if (!checkPermission(updateDTO.getId(), userId, 2)) {
            throw new RuntimeException("没有权限修改该知识库");
        }
        KnowledgeBase knowledgeBase = baseMapper.selectById(updateDTO.getId());
        if (knowledgeBase == null) {
            throw new RuntimeException("知识库不存在");
        }
        BeanUtils.copyProperties(updateDTO, knowledgeBase);
        knowledgeBase.setUpdateTime(LocalDateTime.now());
        baseMapper.updateById(knowledgeBase);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id, Long userId) {
        // 检查权限，只有所有者可以删除
        if (!checkPermission(id, userId, 1)) {
            throw new RuntimeException("没有权限删除该知识库");
        }
        // 删除知识库
        baseMapper.deleteById(id);
        // 删除成员关联
        memberMapper.delete(new LambdaQueryWrapper<KnowledgeBaseMember>()
                .eq(KnowledgeBaseMember::getKnowledgeBaseId, id));
    }

    @Override
    public List<KnowledgeBaseVO> listByUserId(Long userId) {
        log.debug("根据该用户加入的所有数据库");
        // 查询用户加入的所有知识库
        List<KnowledgeBaseMember> members = memberMapper.selectList(new LambdaQueryWrapper<KnowledgeBaseMember>()
                .eq(KnowledgeBaseMember::getUserId, userId));
        if (members.isEmpty()) {
            return new ArrayList<>();
        }
        List<Long> knowledgeBaseIds = members.stream()
                .map(KnowledgeBaseMember::getKnowledgeBaseId)
                .collect(Collectors.toList());
        Map<Long, Integer> roleMap = members.stream()
                .collect(Collectors.toMap(KnowledgeBaseMember::getKnowledgeBaseId, KnowledgeBaseMember::getRole));
        // 查询知识库信息
        List<KnowledgeBase> knowledgeBases = baseMapper.selectByIds(knowledgeBaseIds);
        // 查询所有者信息
        List<Long> ownerIds = knowledgeBases.stream()
                .map(KnowledgeBase::getOwnerId)
                .distinct()
                .collect(Collectors.toList());
        Map<Long, String> ownerNameMap = userMapper.selectByIds(ownerIds).stream()
                .collect(Collectors.toMap(User::getId, User::getNickname));
        // 封装VO
        return knowledgeBases.stream().map(kb -> {
            KnowledgeBaseVO vo = new KnowledgeBaseVO();
            BeanUtils.copyProperties(kb, vo);
            vo.setId(kb.getId().toString());
            vo.setOwnerId(kb.getOwnerId().toString());
            vo.setOwnerName(ownerNameMap.get(kb.getOwnerId()));
            vo.setRole(roleMap.get(kb.getId()));
            return vo;
        }).collect(Collectors.toList());
    }

    @Override
    public List<KnowledgeBaseVO> listPublic() {
        // 查询公开知识库
        List<KnowledgeBase> knowledgeBases = baseMapper.selectList(new LambdaQueryWrapper<KnowledgeBase>()
                .eq(KnowledgeBase::getIsPublic, 1)
                .eq(KnowledgeBase::getStatus, 1));
        if (knowledgeBases.isEmpty()) {
            return new ArrayList<>();
        }
        // 查询所有者信息
        List<Long> ownerIds = knowledgeBases.stream()
                .map(KnowledgeBase::getOwnerId)
                .distinct()
                .collect(Collectors.toList());
        Map<Long, String> ownerNameMap = userMapper.selectByIds(ownerIds).stream()
                .collect(Collectors.toMap(User::getId, User::getNickname));
        // 封装VO
        return knowledgeBases.stream().map(kb -> {
            KnowledgeBaseVO vo = new KnowledgeBaseVO();
            BeanUtils.copyProperties(kb, vo);
            vo.setOwnerName(ownerNameMap.get(kb.getOwnerId()));
            return vo;
        }).collect(Collectors.toList());
    }

    @Override
    public KnowledgeBaseVO getById(Long knowledgeBaseId, Long userId) {
        // 检查知识库是否存在
        KnowledgeBase knowledgeBase = baseMapper.selectById(knowledgeBaseId);
        if (knowledgeBase == null) {
            throw new RuntimeException("知识库不存在");
        }
        // 检查查看权限
        if (!checkPermission(knowledgeBaseId, userId, 4)) {
            throw new RuntimeException("没有权限访问该知识库");
        }
        // 查询所有者名称
        User owner = userMapper.selectById(knowledgeBase.getOwnerId());
        String ownerName = owner != null ? owner.getNickname() : "未知用户";
        // 查询用户角色
        Integer role = null;
        KnowledgeBaseMember member = memberMapper.selectOne(new LambdaQueryWrapper<KnowledgeBaseMember>()
                .eq(KnowledgeBaseMember::getKnowledgeBaseId, knowledgeBaseId)
                .eq(KnowledgeBaseMember::getUserId, userId));
        if (member != null) {
            role = member.getRole();
        }
        // 封装VO
        KnowledgeBaseVO vo = new KnowledgeBaseVO();
        BeanUtils.copyProperties(knowledgeBase, vo);
        vo.setOwnerName(ownerName);
        vo.setRole(role);
        return vo;
    }

    @Override
    public boolean checkPermission(Long knowledgeBaseId, Long userId, Integer requiredRole) {
        // 检查知识库是否存在
        KnowledgeBase knowledgeBase = baseMapper.selectById(knowledgeBaseId);
        if (knowledgeBase == null) {
            return false;
        }
        // 如果是公开知识库且只需要查看权限，直接返回true
        if (knowledgeBase.getIsPublic() == 1 && requiredRole >= 4) {
            return true;
        }
        // 查询用户在知识库中的角色
        KnowledgeBaseMember member = memberMapper.selectOne(new LambdaQueryWrapper<KnowledgeBaseMember>()
                .eq(KnowledgeBaseMember::getKnowledgeBaseId, knowledgeBaseId)
                .eq(KnowledgeBaseMember::getUserId, userId));
        if (member == null) {
            return false;
        }
        // 角色值越小，权限越大
        return member.getRole() <= requiredRole;
    }
}
