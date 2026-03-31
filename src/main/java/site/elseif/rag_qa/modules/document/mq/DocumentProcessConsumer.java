package site.elseif.rag_qa.modules.document.mq;

import com.rabbitmq.client.Channel;

import lombok.extern.slf4j.Slf4j;

import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import com.fasterxml.jackson.databind.ObjectMapper;
import site.elseif.rag_qa.common.service.EmbeddingService;
import site.elseif.rag_qa.common.service.MinioService;
import site.elseif.rag_qa.common.utils.DocumentChunkerUtils;
import site.elseif.rag_qa.common.utils.DocumentParserUtils;
import site.elseif.rag_qa.config.RabbitMQConfig;
import site.elseif.rag_qa.modules.document.domain.Document;
import site.elseif.rag_qa.modules.document.domain.DocumentChunk;
import site.elseif.rag_qa.modules.document.mapper.DocumentChunkMapper;
import site.elseif.rag_qa.modules.document.mapper.DocumentMapper;
import site.elseif.rag_qa.modules.retrieval.domain.DocumentEs;
import site.elseif.rag_qa.modules.retrieval.service.ElasticsearchService;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * 文档处理消息消费者
 */
@Component
@Slf4j
public class DocumentProcessConsumer {

    private final DocumentMapper documentMapper;
    private final DocumentChunkMapper chunkMapper;
    private final MinioService minioService;
    private final DocumentParserUtils parserUtils;
    private final DocumentChunkerUtils chunkerUtils;
    private final EmbeddingService embeddingService;
    private final ObjectMapper objectMapper;
    private final ElasticsearchService elasticsearchService;

    public DocumentProcessConsumer(DocumentMapper documentMapper, DocumentChunkMapper chunkMapper,
                                   MinioService minioService, DocumentParserUtils parserUtils,
                                   DocumentChunkerUtils chunkerUtils, EmbeddingService embeddingService,
                                   ObjectMapper objectMapper, ElasticsearchService elasticsearchService) {
        this.documentMapper = documentMapper;
        this.chunkMapper = chunkMapper;
        this.minioService = minioService;
        this.parserUtils = parserUtils;
        this.chunkerUtils = chunkerUtils;
        this.embeddingService = embeddingService;
        this.objectMapper = objectMapper;
        this.elasticsearchService = elasticsearchService;
    }

    @RabbitListener(queues = RabbitMQConfig.DOCUMENT_PROCESS_QUEUE)
    public void process(Long documentId, Message message, Channel channel) {
        Document document = documentMapper.selectById(documentId);
        if (document == null) {
            log.debug("文档不存在！！！");
            return;
        }
        try {
            // 更新状态为处理中
            document.setStatus(1);
            documentMapper.updateById(document);
            log.debug("doc processing...");
            // 下载文件
            try (InputStream inputStream = minioService.downloadFile(document.getFilePath())) {
                log.debug("doc downloaded...");
                // 解析文档内容
                String content = parserUtils.parse(inputStream, document.getFileType());
                log.debug("doc parsed...");
                // 文档分片
                List<DocumentChunk> chunks = chunkerUtils.chunk(content, documentId, document.getKnowledgeBaseId());
                log.debug("doc chunked...");
                // 批量生成向量
                List<String> contents = chunks.stream().map(DocumentChunk::getContent).toList();
                List<List<Float>> vectors = embeddingService.batchEmbed(contents);
                log.debug("doc vectored...");
                // 保存分片到数据库和ES
                List<DocumentEs> esDocuments = new ArrayList<>();
                log.debug("Doc starting save to MySQL...");
                for (int i = 0; i < chunks.size(); i++) {
                    DocumentChunk chunk = chunks.get(i);
                    List<Float> vector = vectors.get(i);
                    
                    log.debug("vector id: {}, len: {}", i, vector.size());
                    chunk.setVector(objectMapper.writeValueAsString(vector));
                    chunkMapper.insert(chunk);

                    // 封装ES文档
                    DocumentEs esDoc = new DocumentEs();
                    esDoc.setId(chunk.getId().toString());
                    esDoc.setChunkId(chunk.getId());
                    esDoc.setDocumentId(chunk.getDocumentId());
                    esDoc.setKnowledgeBaseId(chunk.getKnowledgeBaseId());
                    esDoc.setDocumentName(document.getName());
                    esDoc.setContent(chunk.getContent());
                    // List<Float>转Float数组
                    esDoc.setVector(vector.toArray(new Float[0]));
                    esDoc.setChunkIndex(chunk.getChunkIndex());
                    esDoc.setCreateTime(System.currentTimeMillis());
                    esDocuments.add(esDoc);
                }
                log.debug("batch write into ES...");
                // 批量写入ES
                elasticsearchService.bulkSaveDocuments(esDocuments);
                // 更新状态为处理完成
                document.setStatus(2);
                document.setChunkCount(chunks.size());
                documentMapper.updateById(document);
                // 手动确认消息
                channel.basicAck(message.getMessageProperties().getDeliveryTag(), false);
            }
        } catch (Exception e) {
            // 更新状态为处理失败
            document.setStatus(3);
            document.setErrorMsg(e.getMessage());
            log.debug("Doc processing failed: {}", e.getMessage());
            documentMapper.updateById(document);
            try {
                // 消息拒绝，不重新入队
                channel.basicNack(message.getMessageProperties().getDeliveryTag(), false, false);
            } catch (Exception ex) {
                ex.printStackTrace();
            }
        }
    }
}
