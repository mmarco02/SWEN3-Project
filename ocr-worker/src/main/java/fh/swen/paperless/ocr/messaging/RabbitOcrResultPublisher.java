package fh.swen.paperless.ocr.messaging;

import fh.swen.paperless.ocr.config.MessagingProperties;
import fh.swen.paperless.ocr.exception.MessagePublishException;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Slf4j
@Component
@AllArgsConstructor
public class RabbitOcrResultPublisher implements OcrResultPublisher {

    private final RabbitTemplate rabbitTemplate;
    private final MessagingProperties properties;

    @Override
    public void publishOcrCompleted(Long documentId, String text) {
        DocumentOcrCompletedEvent event = new DocumentOcrCompletedEvent(documentId, text, LocalDateTime.now());
        String routingKey = properties.ocrCompletedRoutingKey();
        try {
            rabbitTemplate.convertAndSend(properties.exchange(), routingKey, event);
            log.info("Published {} for document {} to exchange {}", routingKey, documentId, properties.exchange());
        } catch (AmqpException e) {
            log.error("Could not publish {} for document {}", routingKey, documentId, e);
            throw new MessagePublishException("Could not publish " + routingKey + " for document " + documentId, e);
        }
    }
}
