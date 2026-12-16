package fh.swen.paperless.search;

import fh.swen.paperless.exception.DocumentSearchException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.elasticsearch.NoSuchIndexException;
import org.springframework.data.elasticsearch.client.elc.NativeQuery;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.SearchHit;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component
public class ElasticsearchDocumentSearch implements DocumentSearch {

    // a search box result list, more hits than that are not useful
    static final int MAX_RESULTS = 50;

    private final ElasticsearchOperations operations;

    public ElasticsearchDocumentSearch(ElasticsearchOperations operations) {
        this.operations = operations;
    }

    @Override
    public List<Long> search(Long ownerId, String query) {
        // full-text over title and content, the title counts double; "AUTO" fuzziness allows 1-2 typos
        // depending on the word length. The owner filter doesn't affect the score.
        NativeQuery search = NativeQuery.builder()
                .withQuery(q -> q.bool(b -> b
                        .must(m -> m.multiMatch(mm -> mm
                                .query(query)
                                .fields("title^2", "content")
                                .fuzziness("AUTO")))
                        .filter(f -> f.term(t -> t.field("ownerId").value(ownerId)))))
                .withPageable(PageRequest.of(0, MAX_RESULTS))
                .build();
        try {
            List<Long> ids = operations.search(search, IndexedDocument.class).getSearchHits().stream()
                    .map(SearchHit::getId)
                    .map(Long::valueOf)
                    .toList();
            log.info("Search for '{}' by user {}: {} hit(s)", query, ownerId, ids.size());
            return ids;
        } catch (NoSuchIndexException e) {
            // the OCR worker creates the index with the first document, before that there is nothing to find
            log.info("Search for '{}' by user {}: index does not exist yet", query, ownerId);
            return List.of();
        } catch (RuntimeException e) {
            log.error("Search for '{}' by user {} failed", query, ownerId, e);
            throw new DocumentSearchException("Could not search documents", e);
        }
    }
}
