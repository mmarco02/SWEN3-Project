package fh.swen.paperless.ocr.search;

import fh.swen.paperless.ocr.domain.OcrJob;
import fh.swen.paperless.ocr.exception.SearchIndexException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.IndexOperations;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class ElasticsearchSearchIndex implements SearchIndex {

    private final ElasticsearchOperations operations;
    private volatile boolean indexReady = false;

    public ElasticsearchSearchIndex(ElasticsearchOperations operations) {
        this.operations = operations;
    }

    // the document id is the id from PostgreSQL, so processing the same document again overwrites the entry
    @Override
    public void index(OcrJob job, String text) {
        try {
            ensureIndex();
            operations.save(new IndexedDocument(job.documentId(), job.ownerId(), job.title(), text));
            log.info("Indexed document {} ({} characters) for full-text search", job.documentId(), text.length());
        } catch (RuntimeException e) {
            log.error("Could not index document {} in Elasticsearch", job.documentId(), e);
            throw new SearchIndexException("Could not index document " + job.documentId(), e);
        }
    }

    // created lazily with the mapping of IndexedDocument, so the worker also starts while Elasticsearch is down.
    // synchronized: the listener runs with several threads, only one of them may create the index
    private synchronized void ensureIndex() {
        if (indexReady) {
            return;
        }
        IndexOperations index = operations.indexOps(IndexedDocument.class);
        if (!index.exists()) {
            index.createWithMapping();
            log.info("Created search index {}", index.getIndexCoordinates().getIndexName());
        }
        indexReady = true;
    }
}
