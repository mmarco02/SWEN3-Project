package fh.swen.paperless.ocr.exception;

/**
 * An external system (MinIO, Tesseract, Elasticsearch, RabbitMQ) failed. Keeps the original exception as the cause.
 */
public abstract class ServiceAgentException extends RuntimeException {
    protected ServiceAgentException(String message, Throwable cause) {
        super(message, cause);
    }
}
