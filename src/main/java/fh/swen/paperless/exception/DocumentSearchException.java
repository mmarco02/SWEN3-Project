package fh.swen.paperless.exception;

/**
 * The search index (Elasticsearch) could not be queried.
 */
public class DocumentSearchException extends ServiceAgentException {
    public DocumentSearchException(String message, Throwable cause) {
        super(message, cause);
    }
}
