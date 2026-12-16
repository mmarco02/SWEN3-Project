package fh.swen.paperless.ocr.exception;

/**
 * The recognized text could not be written to the search index (Elasticsearch).
 */
public class SearchIndexException extends ServiceAgentException {
    public SearchIndexException(String message, Throwable cause) {
        super(message, cause);
    }
}
