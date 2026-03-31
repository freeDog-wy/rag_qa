package site.elseif.rag_qa.modules.document.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import site.elseif.rag_qa.common.domain.R;
import site.elseif.rag_qa.modules.document.service.DocumentService;
import site.elseif.rag_qa.modules.document.vo.DocumentVO;


/**
 * 文档控制器
 */
@RestController
@RequestMapping("/document")
public class DocumentController {

    private final DocumentService documentService;

    public DocumentController(DocumentService documentService) {
        this.documentService = documentService;
    }

    /**
     * 上传文档
     */
    @PostMapping("/upload")
    public R<Void> upload(@RequestParam Long knowledgeBaseId,
                          @RequestParam MultipartFile file,
                          @RequestParam(required = false) String tags,
                          @RequestParam(required = false) String description) {
        documentService.upload(knowledgeBaseId, file, tags, description);
        return R.ok();
    }

    /**
     * 获取知识库下的文档列表
     */
    @GetMapping("/list/{knowledgeBaseId}")
    public R<Page<DocumentVO>> list(@PathVariable Long knowledgeBaseId,
                                   @RequestParam(defaultValue = "1") Integer page,
                                   @RequestParam(defaultValue = "10") Integer size,
                                   @RequestParam(required = false) String keyword) {
        Page<DocumentVO> pageResult = documentService.listByKnowledgeBaseId(knowledgeBaseId, page, size, keyword);
        return R.ok(pageResult);
    }

    /**
     * 删除文档
     */
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        documentService.delete(id);
        return R.ok();
    }

    /**
     * 重新处理文档
     */
    @PostMapping("/reprocess/{id}")
    public R<Void> reprocess(@PathVariable Long id) {
        documentService.reprocess(id);
        return R.ok();
    }
}
