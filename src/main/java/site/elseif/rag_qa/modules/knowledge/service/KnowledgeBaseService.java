package site.elseif.rag_qa.modules.knowledge.service;

import com.baomidou.mybatisplus.extension.service.IService;
import site.elseif.rag_qa.modules.knowledge.domain.KnowledgeBase;
import site.elseif.rag_qa.modules.knowledge.dto.KnowledgeBaseCreateDTO;
import site.elseif.rag_qa.modules.knowledge.dto.KnowledgeBaseUpdateDTO;
import site.elseif.rag_qa.modules.knowledge.vo.KnowledgeBaseVO;

import java.util.List;

/**
 * 知识库服务接口
 */
public interface KnowledgeBaseService extends IService<KnowledgeBase> {

    /**
     * 创建知识库
     */
    void create(KnowledgeBaseCreateDTO createDTO, Long userId);

    /**
     * 更新知识库
     */
    void update(KnowledgeBaseUpdateDTO updateDTO, Long userId);

    /**
     * 删除知识库
     */
    void delete(Long id, Long userId);

    /**
     * 获取用户的知识库列表
     */
    List<KnowledgeBaseVO> listByUserId(Long userId);

    

    /**
     * 获取公开知识库列表
     */
    List<KnowledgeBaseVO> listPublic();

    /**
     * 根据id获取知识库VO
     */
    KnowledgeBaseVO getById(Long knowledgeBaseId, Long userId);

    /**
     * 检查用户是否有知识库的访问权限
     */
    boolean checkPermission(Long knowledgeBaseId, Long userId, Integer requiredRole);
}
