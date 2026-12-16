package fh.swen.paperless.ocr.service;

import fh.swen.paperless.ocr.config.OcrProperties;
import fh.swen.paperless.ocr.domain.OcrJob;
import fh.swen.paperless.ocr.engine.OcrEngine;
import fh.swen.paperless.ocr.exception.FileStorageException;
import fh.swen.paperless.ocr.exception.MessagePublishException;
import fh.swen.paperless.ocr.exception.SearchIndexException;
import fh.swen.paperless.ocr.exception.UnreadableDocumentException;
import fh.swen.paperless.ocr.messaging.OcrResultPublisher;
import fh.swen.paperless.ocr.search.SearchIndex;
import fh.swen.paperless.ocr.storage.FileStorage;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
class OcrServiceTest {

    @Mock
    private FileStorage fileStorage;

    @Mock
    private OcrEngine ocrEngine;

    @Mock
    private SearchIndex searchIndex;

    @Mock
    private OcrResultPublisher resultPublisher;

    private OcrService ocrService;

    @BeforeEach
    void setUp() {
        // niedrige Auflösung, damit das Rendern im Test schnell ist
        ocrService = new OcrService(fileStorage, ocrEngine, searchIndex, resultPublisher, new OcrProperties("/tessdata", "deu+eng", 72));
    }

    private static OcrJob job(String fileName, String contentType) {
        return new OcrJob(10L, 1L, "Mietvertrag", "key-1", fileName, contentType);
    }

    private static byte[] pdfWithPages(int pages) throws IOException {
        try (PDDocument pdf = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            for (int i = 0; i < pages; i++) {
                pdf.addPage(new PDPage());
            }
            pdf.save(out);
            return out.toByteArray();
        }
    }

    private static byte[] png() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(20, 20, BufferedImage.TYPE_INT_RGB), "png", out);
        return out.toByteArray();
    }

    @Test
    void process_pdf_recognizesEveryPage(CapturedOutput output) throws IOException {
        when(fileStorage.load("key-1")).thenReturn(pdfWithPages(2));
        when(ocrEngine.recognize(any(BufferedImage.class))).thenReturn("Seite eins", "Seite zwei");

        ocrService.process(job("mietvertrag.pdf", "application/pdf"));

        // Tesseract liest nur Bilder: jede PDF-Seite wird gerendert und einzeln erkannt,
        // der gesamte Text geht dann an den REST-Server
        verify(ocrEngine, times(2)).recognize(any(BufferedImage.class));
        verify(resultPublisher).publishOcrCompleted(10L, "Seite eins\n\nSeite zwei");
        assertThat(output).contains("OCR job for document 10 (mietvertrag.pdf) started")
                .contains("Document 10: 2 page(s) recognized")
                .contains("OCR for document 10 finished: 22 characters");
    }

    @Test
    void process_image_recognizesImageDirectly() throws IOException {
        when(fileStorage.load("key-1")).thenReturn(png());
        when(ocrEngine.recognize(any(BufferedImage.class))).thenReturn("Hello World");

        ocrService.process(job("scan.png", "image/png"));

        // erst in den Suchindex schreiben, dann erst dem REST-Server melden
        InOrder order = inOrder(searchIndex, resultPublisher);
        order.verify(searchIndex).index(job("scan.png", "image/png"), "Hello World");
        order.verify(resultPublisher).publishOcrCompleted(10L, "Hello World");
    }

    @Test
    void process_publishesNothing_whenIndexingFails() throws IOException {
        when(fileStorage.load("key-1")).thenReturn(png());
        when(ocrEngine.recognize(any(BufferedImage.class))).thenReturn("Hello World");
        SearchIndexException elasticDown = new SearchIndexException("Could not index document 10", new IOException("down"));
        doThrow(elasticDown).when(searchIndex).index(job("scan.png", "image/png"), "Hello World");

        // Nachricht landet über den Listener in der Dead Letter Queue und kann später erneut verarbeitet werden
        assertThatThrownBy(() -> ocrService.process(job("scan.png", "image/png"))).isSameAs(elasticDown);
        verify(resultPublisher, never()).publishOcrCompleted(any(), any());
    }

    @Test
    void process_passesPublishErrorOn() throws IOException {
        when(fileStorage.load("key-1")).thenReturn(png());
        when(ocrEngine.recognize(any(BufferedImage.class))).thenReturn("Hello World");
        MessagePublishException brokerDown = new MessagePublishException("Could not publish", new IOException("down"));
        doThrow(brokerDown).when(resultPublisher).publishOcrCompleted(10L, "Hello World");

        assertThatThrownBy(() -> ocrService.process(job("scan.png", "image/png"))).isSameAs(brokerDown);
    }

    @Test
    void process_throwsUnreadableDocumentException_whenPdfIsBroken() {
        when(fileStorage.load("key-1")).thenReturn("kein PDF".getBytes());

        assertThatThrownBy(() -> ocrService.process(job("kaputt.pdf", "application/pdf")))
                .isInstanceOf(UnreadableDocumentException.class)
                .hasMessageContaining("not a readable PDF");
        verifyNoInteractions(ocrEngine, resultPublisher);
    }

    @Test
    void process_throwsUnreadableDocumentException_whenImageFormatUnsupported() {
        // ImageIO kennt WebP nicht und liefert null
        when(fileStorage.load("key-1")).thenReturn("RIFF....WEBPVP8 ".getBytes());

        assertThatThrownBy(() -> ocrService.process(job("foto.webp", "image/webp")))
                .isInstanceOf(UnreadableDocumentException.class)
                .hasMessageContaining("unsupported image format (image/webp)");
        verifyNoInteractions(ocrEngine);
    }

    @Test
    void process_passesStorageErrorOn() {
        FileStorageException minioDown = new FileStorageException("Could not load file key-1", new IOException("down"));
        when(fileStorage.load("key-1")).thenThrow(minioDown);

        assertThatThrownBy(() -> ocrService.process(job("mietvertrag.pdf", "application/pdf"))).isSameAs(minioDown);
        verifyNoInteractions(ocrEngine);
    }
}
