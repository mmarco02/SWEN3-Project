package fh.swen.paperless.search;

import java.util.List;

/**
 * Full-text search over title and OCR text of the documents. Implemented by {@link ElasticsearchDocumentSearch}.
 */
public interface DocumentSearch {

    /**
     * @return the ids of the owner's documents that match the query, best match first
     */
    List<Long> search(Long ownerId, String query);
}
