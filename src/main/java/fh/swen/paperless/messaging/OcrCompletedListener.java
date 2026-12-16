package fh.swen.paperless.messaging;

import fh.swen.paperless.exception.NotFoundException;
import fh.swen.paperless.service.DocumentService;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * Consumes the "document.ocr-completed" messages of the OCR worker and stores the text on the document.
 * Invalid messages are rejected without requeue, RabbitMQ then moves them to the dead letter queue.
 */
@Slf4j
@Component
@AllArgsConstructor
public class OcrCompletedListener {

    private final DocumentService documentService;

    @RabbitListener(queues = "${paperless.messaging.ocr-completed-queue}")
    public void onOcrCompleted(DocumentOcrCompletedEvent event) {
        log.info("Received document.ocr-completed for document {}", event.documentId());
        if (event.documentId() == null || event.text() == null) {
            log.error("Rejected document.ocr-completed message: documentId and text are required");
            throw new AmqpRejectAndDontRequeueException("documentId and text are required");
        }
        try {
            documentService.saveContent(event.documentId(), event.text());
        } catch (NotFoundException e) {
            // the document was deleted while the OCR was running; nothing to store, the message is done
            log.warn("Document {} no longer exists, OCR text discarded", event.documentId());
        }
    }
}
