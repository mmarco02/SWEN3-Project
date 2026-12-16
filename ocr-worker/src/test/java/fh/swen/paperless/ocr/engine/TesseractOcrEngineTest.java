package fh.swen.paperless.ocr.engine;

import fh.swen.paperless.ocr.config.OcrProperties;
import fh.swen.paperless.ocr.exception.OcrException;
import net.sourceforge.tess4j.ITesseract;
import net.sourceforge.tess4j.TesseractException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.awt.image.BufferedImage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TesseractOcrEngineTest {

    // das native Tesseract wird gemockt, der Test läuft also auch ohne installiertes Tesseract
    @Mock
    private ITesseract tesseract;

    private final BufferedImage image = new BufferedImage(10, 10, BufferedImage.TYPE_BYTE_GRAY);

    private TesseractOcrEngine engine() {
        return new TesseractOcrEngine(new OcrProperties("/tessdata", "deu+eng", 300), () -> tesseract);
    }

    @Test
    void recognize_configuresTesseractAndReturnsText() throws Exception {
        when(tesseract.doOCR(image)).thenReturn("  Hello World\n");

        assertThat(engine().recognize(image)).isEqualTo("Hello World");

        verify(tesseract).setDatapath("/tessdata");
        verify(tesseract).setLanguage("deu+eng");
        verify(tesseract).setVariable("user_defined_dpi", "300");
    }

    @Test
    void recognize_throwsOcrException_whenTesseractFails() throws Exception {
        TesseractException failure = new TesseractException("Failed loading language 'deu'");
        when(tesseract.doOCR(image)).thenThrow(failure);

        assertThatThrownBy(() -> engine().recognize(image))
                .isInstanceOf(OcrException.class)
                .hasCause(failure);
    }

    @Test
    void recognize_throwsOcrException_whenNativeLibraryMissing() throws Exception {
        // passiert, wenn Tesseract nicht installiert ist (z. B. lokal ohne Tesseract)
        when(tesseract.doOCR(image)).thenThrow(new UnsatisfiedLinkError("Unable to load library 'tesseract'"));

        assertThatThrownBy(() -> engine().recognize(image))
                .isInstanceOf(OcrException.class)
                .hasCauseInstanceOf(UnsatisfiedLinkError.class);
    }
}
