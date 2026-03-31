package site.elseif.rag_qa.modules.document.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import org.springframework.web.multipart.MultipartFile;
import site.elseif.rag_qa.modules.document.domain.Document;
import site.elseif.rag_qa.modules.document.vo.DocumentVO;


/**
 * 文档服务接口
 */
public interface DocumentService extends IService<Document> {

    /**
     * 上传文档
     */
    void upload(Long knowledgeBaseId, MultipartFile file, String tags, String description);

    /**
     * 获取知识库下的文档列表
     */
    Page<DocumentVO> listByKnowledgeBaseId(Long knowledgeBaseId, Integer page, Integer size, String keyword);

    /**
     * 删除文档
     */
    void delete(Long id);

    /**
     * 重新处理文档
     */
    void reprocess(Long id);
}
