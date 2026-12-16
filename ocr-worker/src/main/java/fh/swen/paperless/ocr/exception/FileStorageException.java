package fh.swen.paperless.ocr.exception;

/**
 * A file could not be loaded from MinIO.
 */
public class FileStorageException extends ServiceAgentException {
    public FileStorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
