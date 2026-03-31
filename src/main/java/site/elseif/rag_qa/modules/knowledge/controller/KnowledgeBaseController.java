package site.elseif.rag_qa.modules.knowledge.controller;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import site.elseif.rag_qa.common.domain.R;
import site.elseif.rag_qa.common.utils.SecurityUtils;
import site.elseif.rag_qa.modules.knowledge.dto.KnowledgeBaseCreateDTO;
import site.elseif.rag_qa.modules.knowledge.dto.KnowledgeBaseUpdateDTO;
import site.elseif.rag_qa.modules.knowledge.service.KnowledgeBaseService;
import site.elseif.rag_qa.modules.knowledge.vo.KnowledgeBaseVO;

import java.util.List;

/**
 * 知识库控制器
 */
@RestController
@RequestMapping("/knowledge-base")
public class KnowledgeBaseController {

    private final KnowledgeBaseService knowledgeBaseService;

    public KnowledgeBaseController(KnowledgeBaseService knowledgeBaseService) {
        this.knowledgeBaseService = knowledgeBaseService;
    }

    /**
     * 创建知识库
     */
    @PostMapping
    public R<Void> create(@Valid @RequestBody KnowledgeBaseCreateDTO createDTO) {
        Long userId = SecurityUtils.getCurrentUserId();
        knowledgeBaseService.create(createDTO, userId);
        return R.ok();
    }

    /**
     * 更新知识库
     */
    @PutMapping
    public R<Void> update(@Valid @RequestBody KnowledgeBaseUpdateDTO updateDTO) {
        Long userId = SecurityUtils.getCurrentUserId();
        knowledgeBaseService.update(updateDTO, userId);
        return R.ok();
    }

    /**
     * 删除知识库
     */
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        Long userId = SecurityUtils.getCurrentUserId();
        knowledgeBaseService.delete(id, userId);
        return R.ok();
    }

    /**
     * 获取我的知识库列表
     */
    @GetMapping("/my")
    public R<List<KnowledgeBaseVO>> myList() {
        Long userId = SecurityUtils.getCurrentUserId();
        List<KnowledgeBaseVO> list = knowledgeBaseService.listByUserId(userId);
        return R.ok(list);
    }

    /**
     * 获取公开知识库列表
     */
    @GetMapping("/public")
    public R<List<KnowledgeBaseVO>> publicList() {
        List<KnowledgeBaseVO> list = knowledgeBaseService.listPublic();
        return R.ok(list);
    }

    /**
     * 根据id获取知识库详情
     */
    @GetMapping("/{knowledgeBaseId}")
    public R<KnowledgeBaseVO> getById(@PathVariable Long knowledgeBaseId) {
        Long userId = SecurityUtils.getCurrentUserId();
        KnowledgeBaseVO vo = knowledgeBaseService.getById(knowledgeBaseId, userId);
        return R.ok(vo);
    }
}
