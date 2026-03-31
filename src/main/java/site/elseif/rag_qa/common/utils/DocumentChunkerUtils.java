package site.elseif.rag_qa.common.utils;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import site.elseif.rag_qa.modules.document.domain.DocumentChunk;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 文档分片工具类
 */
@Component
public class DocumentChunkerUtils {

    @Value("${document.chunk-size:1000}")
    private Integer chunkSize;

    @Value("${document.chunk-overlap:200}")
    private Integer chunkOverlap;

    /**
     * 中文句子分隔符正则
     */
    private static final Pattern SENTENCE_PATTERN = Pattern.compile("[^。！？.!?]+[。！？.!?]?");

    /**
     * 文档分片
     */
    public List<DocumentChunk> chunk(String content, Long documentId, Long knowledgeBaseId) {
        List<DocumentChunk> chunks = new ArrayList<>();
        if (content == null || content.trim().isEmpty()) {
            return chunks;
        }
        // 先按句子拆分
        List<String> sentences = new ArrayList<>();
        Matcher matcher = SENTENCE_PATTERN.matcher(content);
        while (matcher.find()) {
            String sentence = matcher.group().trim();
            if (!sentence.isEmpty()) {
                sentences.add(sentence);
            }
        }
        if (sentences.isEmpty()) {
            return chunks;
        }
        // 合并句子成分片
        StringBuilder currentChunk = new StringBuilder();
        int currentPos = 0;
        int chunkIndex = 0;
        for (int i = 0; i < sentences.size(); i++) {
            String sentence = sentences.get(i);
            if (currentChunk.length() + sentence.length() <= chunkSize) {
                currentChunk.append(sentence);
            } else {
                // 保存当前分片
                if (currentChunk.length() > 0) {
                    DocumentChunk chunk = new DocumentChunk();
                    chunk.setDocumentId(documentId);
                    chunk.setKnowledgeBaseId(knowledgeBaseId);
                    chunk.setChunkIndex(chunkIndex++);
                    chunk.setContent(currentChunk.toString());
                    chunk.setStartPos(currentPos);
                    chunk.setEndPos(currentPos + currentChunk.length());
                    chunks.add(chunk);
                    // 重叠部分
                    int overlapStart = Math.max(0, currentChunk.length() - chunkOverlap);
                    String overlap = currentChunk.substring(overlapStart);
                    currentChunk = new StringBuilder(overlap);
                    currentPos += overlapStart;
                    // 添加当前句子
                    currentChunk.append(sentence);
                } else {
                    // 单个句子超过分片大小，直接作为一个分片
                    DocumentChunk chunk = new DocumentChunk();
                    chunk.setDocumentId(documentId);
                    chunk.setKnowledgeBaseId(knowledgeBaseId);
                    chunk.setChunkIndex(chunkIndex++);
                    chunk.setContent(sentence);
                    chunk.setStartPos(currentPos);
                    chunk.setEndPos(currentPos + sentence.length());
                    chunks.add(chunk);
                    currentPos += sentence.length();
                }
            }
        }
        // 处理最后一个分片
        if (currentChunk.length() > 0) {
            DocumentChunk chunk = new DocumentChunk();
            chunk.setDocumentId(documentId);
            chunk.setKnowledgeBaseId(knowledgeBaseId);
            chunk.setChunkIndex(chunkIndex);
            chunk.setContent(currentChunk.toString());
            chunk.setStartPos(currentPos);
            chunk.setEndPos(currentPos + currentChunk.length());
            chunks.add(chunk);
        }
        return chunks;
    }
}
