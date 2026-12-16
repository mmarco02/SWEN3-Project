package fh.swen.paperless.messaging;

import java.time.LocalDateTime;

/**
 * JSON message the OCR worker sends after the OCR (same fields as its DocumentOcrCompletedEvent).
 */
public record DocumentOcrCompletedEvent(Long documentId, String text, LocalDateTime completedAt) {
}
