package fh.swen.paperless.ocr.storage;

/**
 * Read access to the uploaded document files. Implemented by {@link MinioFileStorage}.
 */
public interface FileStorage {

    byte[] load(String key);
}
