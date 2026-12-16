package fh.swen.paperless.ocr.search;

import fh.swen.paperless.ocr.domain.OcrJob;

/**
 * Full-text search index for the recognized text. Implemented by {@link ElasticsearchSearchIndex}.
 */
public interface SearchIndex {

    void index(OcrJob job, String text);
}
