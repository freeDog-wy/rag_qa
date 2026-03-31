package site.elseif.rag_qa.modules.document.mq;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import site.elseif.rag_qa.config.RabbitMQConfig;

/**
 * 文档处理消息生产者
 */
@Component
public class DocumentProcessProducer {

    private final RabbitTemplate rabbitTemplate;

    public DocumentProcessProducer(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    /**
     * 发送文档处理消息
     */
    public void send(Long documentId) {
        rabbitTemplate.convertAndSend(RabbitMQConfig.DOCUMENT_PROCESS_QUEUE, documentId);
    }
}
