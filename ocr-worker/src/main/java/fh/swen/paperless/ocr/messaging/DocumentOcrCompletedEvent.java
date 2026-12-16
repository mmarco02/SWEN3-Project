package fh.swen.paperless.ocr.messaging;

import java.time.LocalDateTime;

/**
 * JSON message sent after the OCR of a document, the REST server stores the text.
 * Later also the input of the GenAI worker.
 */
public record DocumentOcrCompletedEvent(Long documentId, String text, LocalDateTime completedAt) {
}
