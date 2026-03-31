package site.elseif.rag_qa.modules.retrieval.service;

import site.elseif.rag_qa.modules.retrieval.vo.RetrievalResultVO;
import java.util.List;

/**
 * 检索服务接口
 */
public interface RetrievalService {

    /**
     * 检索相关文档
     * @param query 查询问题
     * @param knowledgeBaseId 知识库ID
     * @return 检索结果
     */
    List<RetrievalResultVO> retrieve(String query, Long knowledgeBaseId);
}
