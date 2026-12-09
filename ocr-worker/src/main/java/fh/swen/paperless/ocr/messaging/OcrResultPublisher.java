package fh.swen.paperless.ocr.messaging;

import fh.swen.paperless.ocr.exception.MessagePublishException;

/**
 * Publishes the OCR results to the message broker. Implemented by {@link RabbitOcrResultPublisher},
 * the service only depends on this interface.
 */
public interface OcrResultPublisher {

    /**
     * Announces the recognized text of a document, the REST server stores it.
     *
     * @throws MessagePublishException if the broker is not reachable
     */
    void publishOcrCompleted(Long documentId, String text);
}
