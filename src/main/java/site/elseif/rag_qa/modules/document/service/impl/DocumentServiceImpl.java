package site.elseif.rag_qa.modules.document.service.impl;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import site.elseif.rag_qa.common.service.MinioService;
import site.elseif.rag_qa.common.utils.SecurityUtils;
import site.elseif.rag_qa.modules.document.domain.Document;
import site.elseif.rag_qa.modules.document.mapper.DocumentMapper;
import site.elseif.rag_qa.modules.document.mq.DocumentProcessProducer;
import site.elseif.rag_qa.modules.document.service.DocumentService;
import site.elseif.rag_qa.modules.document.vo.DocumentVO;
import site.elseif.rag_qa.modules.knowledge.service.KnowledgeBaseService;
import site.elseif.rag_qa.modules.retrieval.service.ElasticsearchService;
import site.elseif.rag_qa.modules.user.domain.User;
import site.elseif.rag_qa.modules.user.mapper.UserMapper;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 文档服务实现类
 */
@Service
public class DocumentServiceImpl extends ServiceImpl<DocumentMapper, Document> implements DocumentService {

    private final MinioService minioService;
    private final KnowledgeBaseService knowledgeBaseService;
    private final DocumentProcessProducer processProducer;
    private final UserMapper userMapper;
    private final ElasticsearchService elasticsearchService;

    public DocumentServiceImpl(MinioService minioService, KnowledgeBaseService knowledgeBaseService,
                               DocumentProcessProducer processProducer, UserMapper userMapper,
                               ElasticsearchService elasticsearchService) {
        this.minioService = minioService;
        this.knowledgeBaseService = knowledgeBaseService;
        this.processProducer = processProducer;
        this.userMapper = userMapper;
        this.elasticsearchService = elasticsearchService;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void upload(Long knowledgeBaseId, MultipartFile file, String tags, String description) {
        Long userId = SecurityUtils.getCurrentUserId();
        // 检查用户是否有知识库的编辑权限
        if (!knowledgeBaseService.checkPermission(knowledgeBaseId, userId, 3)) {
            throw new RuntimeException("没有权限上传文档到该知识库");
        }
        // 生成文件名
        String originalFilename = file.getOriginalFilename();
        String fileType = originalFilename.substring(originalFilename.lastIndexOf(".") + 1);
        String fileName = IdUtil.getSnowflakeNextIdStr() + "." + fileType;
        // 上传到MinIO
        minioService.uploadFile(file, fileName);
        // 保存文档信息
        Document document = new Document();
        document.setKnowledgeBaseId(knowledgeBaseId);
        document.setName(originalFilename);
        document.setOriginalName(originalFilename);
        document.setFileType(fileType);
        document.setFileSize(file.getSize());
        document.setFilePath(fileName);
        document.setStatus(0); // 待处理
        document.setTags(tags);
        document.setDescription(description);
        document.setCreateBy(userId);
        document.setCreateTime(LocalDateTime.now());
        document.setUpdateTime(LocalDateTime.now());
        baseMapper.insert(document);
        // 发送异步处理消息
        processProducer.send(document.getId());
    }

    @Override
    public Page<DocumentVO> listByKnowledgeBaseId(Long knowledgeBaseId, Integer page, Integer size, String keyword) {
        Long userId = SecurityUtils.getCurrentUserId();
        // 检查用户是否有知识库的查看权限
        if (!knowledgeBaseService.checkPermission(knowledgeBaseId, userId, 4)) {
            throw new RuntimeException("没有权限访问该知识库");
        }
        // 分页查询文档列表
        Page<Document> pageParam = new Page<>(page, size);
        LambdaQueryWrapper<Document> wrapper = new LambdaQueryWrapper<Document>()
                .eq(Document::getKnowledgeBaseId, knowledgeBaseId)
                .like(StrUtil.isNotBlank(keyword), Document::getName, keyword)
                .orderByDesc(Document::getCreateTime);
        Page<Document> documentPage = baseMapper.selectPage(pageParam, wrapper);

        if (documentPage.getRecords().isEmpty()) {
            return new Page<>(page, size, 0);
        }
        // 查询创建人信息
        List<Long> userIds = documentPage.getRecords().stream()
                .map(Document::getCreateBy)
                .distinct()
                .collect(Collectors.toList());
        Map<Long, String> userNameMap = userMapper.selectByIds(userIds).stream()
                .collect(Collectors.toMap(User::getId, User::getNickname));
        // 封装VO
        List<DocumentVO> voList = documentPage.getRecords().stream().map(doc -> {
            DocumentVO vo = new DocumentVO();
            BeanUtils.copyProperties(doc, vo);
            vo.setCreateByName(userNameMap.get(doc.getCreateBy()));
            vo.setId(doc.getId().toString());
            vo.setKnowledgeBaseId(doc.getKnowledgeBaseId().toString());
            return vo;
        }).collect(Collectors.toList());

        // 构建分页返回对象
        Page<DocumentVO> voPage = new Page<>(page, size, documentPage.getTotal());
        voPage.setRecords(voList);
        return voPage;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        Long userId = SecurityUtils.getCurrentUserId();
        Document document = baseMapper.selectById(id);
        if (document == null) {
            throw new RuntimeException("文档不存在");
        }
        // 检查用户是否有知识库的编辑权限
        if (!knowledgeBaseService.checkPermission(document.getKnowledgeBaseId(), userId, 3)) {
            throw new RuntimeException("没有权限删除该文档");
        }
        // 删除MinIO文件
        minioService.deleteFile(document.getFilePath());
        // 删除ES中的分片数据
        try {
            elasticsearchService.deleteByDocumentId(id);
        } catch (IOException e) {
            // TODO Auto-generated catch block
            e.printStackTrace();
        }
        // 删除数据库记录
        baseMapper.deleteById(id);
        
    }

    @Override
    public void reprocess(Long id) {
        Long userId = SecurityUtils.getCurrentUserId();
        Document document = baseMapper.selectById(id);
        if (document == null) {
            throw new RuntimeException("文档不存在");
        }
        // 检查用户是否有知识库的编辑权限
        if (!knowledgeBaseService.checkPermission(document.getKnowledgeBaseId(), userId, 3)) {
            throw new RuntimeException("没有权限重新处理该文档");
        }
        // 更新状态为待处理
        document.setStatus(0);
        document.setErrorMsg(null);
        baseMapper.updateById(document);
        // 发送处理消息
        processProducer.send(document.getId());
    }
}
