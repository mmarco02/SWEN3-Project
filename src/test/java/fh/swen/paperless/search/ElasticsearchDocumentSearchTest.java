package fh.swen.paperless.search;

import fh.swen.paperless.exception.DocumentSearchException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.elasticsearch.NoSuchIndexException;
import org.springframework.data.elasticsearch.client.elc.NativeQuery;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.SearchHit;
import org.springframework.data.elasticsearch.core.SearchHits;
import org.springframework.data.elasticsearch.core.query.Query;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ElasticsearchDocumentSearchTest {

    @Mock
    private ElasticsearchOperations operations;

    private ElasticsearchDocumentSearch search;

    @BeforeEach
    void setUp() {
        search = new ElasticsearchDocumentSearch(operations);
    }

    @SuppressWarnings("unchecked")
    private static SearchHits<IndexedDocument> hits(String... ids) {
        SearchHits<IndexedDocument> hits = mock(SearchHits.class);
        List<SearchHit<IndexedDocument>> list = new ArrayList<>();
        for (String id : ids) {
            SearchHit<IndexedDocument> hit = mock(SearchHit.class);
            when(hit.getId()).thenReturn(id);
            list.add(hit);
        }
        when(hits.getSearchHits()).thenReturn(list);
        return hits;
    }

    @Test
    void search_returnsIdsInOrderOfHits() {
        SearchHits<IndexedDocument> hits = hits("20", "10");
        when(operations.search(any(Query.class), eq(IndexedDocument.class))).thenReturn(hits);

        assertThat(search.search(1L, "hello")).containsExactly(20L, 10L);
    }

    @Test
    void search_sendsFuzzyFullTextQueryFilteredByOwner() {
        SearchHits<IndexedDocument> hits = hits();
        when(operations.search(any(Query.class), eq(IndexedDocument.class))).thenReturn(hits);

        search.search(1L, "hello");

        ArgumentCaptor<Query> captor = ArgumentCaptor.forClass(Query.class);
        verify(operations).search(captor.capture(), eq(IndexedDocument.class));
        NativeQuery query = (NativeQuery) captor.getValue();
        // Volltext über Titel und OCR-Text, Tippfehler erlaubt, nur Dokumente des Users
        assertThat(query.getQuery().toString())
                .contains("\"multi_match\"")
                .contains("\"query\":\"hello\"")
                .contains("\"title^2\"", "\"content\"")
                .contains("\"fuzziness\":\"AUTO\"")
                .contains("\"term\":{\"ownerId\":{\"value\":1}}");
        assertThat(query.getPageable().getPageSize()).isEqualTo(ElasticsearchDocumentSearch.MAX_RESULTS);
    }

    @Test
    void search_returnsEmptyList_whenIndexDoesNotExistYet() {
        when(operations.search(any(Query.class), eq(IndexedDocument.class)))
                .thenThrow(new NoSuchIndexException("documents"));

        // vor dem ersten OCR-Ergebnis gibt es den Index noch nicht -> kein Fehler, nur keine Treffer
        assertThat(search.search(1L, "hello")).isEmpty();
    }

    @Test
    void search_throwsDocumentSearchException_whenElasticsearchIsDown() {
        DataAccessResourceFailureException down = new DataAccessResourceFailureException("Connection refused");
        when(operations.search(any(Query.class), eq(IndexedDocument.class))).thenThrow(down);

        assertThatThrownBy(() -> search.search(1L, "hello"))
                .isInstanceOf(DocumentSearchException.class)
                .hasCause(down);
    }
}
