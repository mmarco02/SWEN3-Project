package fh.swen.paperless.ocr.engine;

import java.awt.image.BufferedImage;

/**
 * Recognizes the text in an image. Implemented by {@link TesseractOcrEngine}.
 */
public interface OcrEngine {

    String recognize(BufferedImage image);
}
