package fh.swen.paperless.ocr.engine;

import fh.swen.paperless.ocr.config.OcrProperties;
import fh.swen.paperless.ocr.exception.OcrException;
import lombok.extern.slf4j.Slf4j;
import net.sourceforge.tess4j.ITesseract;
import net.sourceforge.tess4j.Tesseract;
import net.sourceforge.tess4j.TesseractException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.awt.image.BufferedImage;
import java.util.function.Supplier;

/**
 * OCR with Tesseract via Tess4J. Tess4J calls the native Tesseract library, which is installed
 * in the Docker image together with the language files.
 */
@Slf4j
@Component
public class TesseractOcrEngine implements OcrEngine {

    private final OcrProperties properties;
    private final Supplier<ITesseract> tesseractFactory;

    @Autowired
    public TesseractOcrEngine(OcrProperties properties) {
        this(properties, Tesseract::new);
    }

    // lets the tests pass a mock instead of the native Tesseract
    TesseractOcrEngine(OcrProperties properties, Supplier<ITesseract> tesseractFactory) {
        this.properties = properties;
        this.tesseractFactory = tesseractFactory;
    }

    @Override
    public String recognize(BufferedImage image) {
        // a Tesseract instance is not thread-safe, so every call gets its own
        ITesseract tesseract = tesseractFactory.get();
        tesseract.setDatapath(properties.tessdataPath());
        tesseract.setLanguage(properties.language());
        tesseract.setVariable("user_defined_dpi", String.valueOf(properties.dpi()));
        try {
            return tesseract.doOCR(image).strip();
        } catch (TesseractException | RuntimeException | LinkageError e) {
            // LinkageError: native library missing or not loadable
            log.error("Tesseract failed (language {}, tessdata {})", properties.language(), properties.tessdataPath(), e);
            throw new OcrException("OCR failed", e);
        }
    }
}
