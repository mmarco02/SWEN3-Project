package fh.swen.paperless.ocr.domain;

/**
 * A document that has to be run through OCR. Independent of the message format,
 * the listener translates the incoming message into this.
 * Title and owner are not needed for the OCR itself, but go into the search index together with the text.
 */
public record OcrJob(Long documentId, Long ownerId, String title, String storageKey, String fileName, String contentType) {
}
