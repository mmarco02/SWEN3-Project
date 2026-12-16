package fh.swen.paperless.ocr.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Tesseract settings, bound from the "ocr.*" properties.
 *
 * @param tessdataPath folder with the trained language files (*.traineddata)
 * @param language     Tesseract languages, e.g. "deu+eng"
 * @param dpi          resolution PDF pages are rendered with before the OCR
 */
@ConfigurationProperties(prefix = "ocr")
public record OcrProperties(String tessdataPath, String language, int dpi) {
}
