package fh.swen.paperless.ocr.service;

import fh.swen.paperless.ocr.config.OcrProperties;
import fh.swen.paperless.ocr.domain.OcrJob;
import fh.swen.paperless.ocr.engine.OcrEngine;
import fh.swen.paperless.ocr.exception.UnreadableDocumentException;
import fh.swen.paperless.ocr.messaging.OcrResultPublisher;
import fh.swen.paperless.ocr.search.SearchIndex;
import fh.swen.paperless.ocr.storage.FileStorage;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Runs the OCR for a document: loads the file from MinIO, turns it into images
 * (one per PDF page, or the uploaded image itself) and lets Tesseract read the text.
 * The text is written to the search index and then published as "document.ocr-completed",
 * the REST server stores it. Indexing comes first: if Elasticsearch is down, nothing is published
 * and the message goes to the dead letter queue, from where it can be processed again later.
 */
@Slf4j
@Service
@AllArgsConstructor
public class OcrService {

    private static final String PDF = "application/pdf";

    private final FileStorage fileStorage;
    private final OcrEngine ocrEngine;
    private final SearchIndex searchIndex;
    private final OcrResultPublisher resultPublisher;
    private final OcrProperties properties;

    public void process(OcrJob job) {
        log.info("OCR job for document {} ({}) started", job.documentId(), job.fileName());
        byte[] content = fileStorage.load(job.storageKey());

        String text = PDF.equals(job.contentType())
                ? recognizePdf(job, content)
                : recognizeImage(job, content);

        log.info("OCR for document {} finished: {} characters", job.documentId(), text.length());
        searchIndex.index(job, text);
        resultPublisher.publishOcrCompleted(job.documentId(), text);
    }

    private String recognizePdf(OcrJob job, byte[] content) {
        List<String> pages = new ArrayList<>();
        try (PDDocument pdf = Loader.loadPDF(content)) {
            PDFRenderer renderer = new PDFRenderer(pdf);
            for (int page = 0; page < pdf.getNumberOfPages(); page++) {
                BufferedImage image = renderer.renderImageWithDPI(page, properties.dpi(), ImageType.GRAY);
                pages.add(ocrEngine.recognize(image));
            }
        } catch (IOException e) {
            throw new UnreadableDocumentException("Document " + job.documentId() + " is not a readable PDF", e);
        }
        log.info("Document {}: {} page(s) recognized", job.documentId(), pages.size());
        return String.join("\n\n", pages).strip();
    }

    // ImageIO reads PNG, JPEG and GIF; it returns null for formats it doesn't know
    private String recognizeImage(OcrJob job, byte[] content) {
        BufferedImage image;
        try {
            image = ImageIO.read(new ByteArrayInputStream(content));
        } catch (IOException e) {
            throw new UnreadableDocumentException("Document " + job.documentId() + " is not a readable image", e);
        }
        if (image == null) {
            throw new UnreadableDocumentException(
                    "Document " + job.documentId() + " has an unsupported image format (" + job.contentType() + ")");
        }
        return ocrEngine.recognize(image);
    }
}
