package fh.swen.paperless.ocr.exception;

/**
 * Tesseract could not run, e.g. the native library or the language files are missing.
 */
public class OcrException extends ServiceAgentException {
    public OcrException(String message, Throwable cause) {
        super(message, cause);
    }
}
