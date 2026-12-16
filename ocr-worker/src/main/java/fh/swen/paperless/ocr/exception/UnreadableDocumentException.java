package fh.swen.paperless.ocr.exception;

/**
 * The file is not a readable PDF or image (broken file or unsupported format).
 * Retrying would not help, so the message goes to the dead letter queue.
 */
public class UnreadableDocumentException extends RuntimeException {
    public UnreadableDocumentException(String message) {
        super(message);
    }

    public UnreadableDocumentException(String message, Throwable cause) {
        super(message, cause);
    }
}
