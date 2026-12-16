package fh.swen.paperless.ocr.search;

import fh.swen.paperless.ocr.domain.OcrJob;
import fh.swen.paperless.ocr.exception.SearchIndexException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.IndexOperations;
import org.springframework.data.elasticsearch.core.mapping.IndexCoordinates;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ElasticsearchSearchIndexTest {

    private static final OcrJob JOB = new OcrJob(10L, 1L, "Mietvertrag", "key-1", "mietvertrag.pdf", "application/pdf");

    @Mock
    private ElasticsearchOperations operations;

    @Mock
    private IndexOperations indexOperations;

    private ElasticsearchSearchIndex searchIndex;

    @BeforeEach
    void setUp() {
        searchIndex = new ElasticsearchSearchIndex(operations);
        when(operations.indexOps(IndexedDocument.class)).thenReturn(indexOperations);
    }

    @Test
    void index_createsIndexOnFirstWriteAndSavesDocument() {
        when(indexOperations.exists()).thenReturn(false);
        when(indexOperations.getIndexCoordinates()).thenReturn(IndexCoordinates.of("documents"));

        searchIndex.index(JOB, "Hello World");
        searchIndex.index(JOB, "Hello World");

        // Index mit Mapping nur beim ersten Schreiben anlegen, danach nicht mehr nachfragen
        verify(indexOperations).createWithMapping();
        verify(operations, times(1)).indexOps(IndexedDocument.class);
        verify(operations, times(2)).save(new IndexedDocument(10L, 1L, "Mietvertrag", "Hello World"));
    }

    @Test
    void index_createsIndexOnlyOnce_whenCalledInParallel() throws Exception {
        when(indexOperations.exists()).thenReturn(false);
        when(indexOperations.getIndexCoordinates()).thenReturn(IndexCoordinates.of("documents"));

        // der Listener läuft mit mehreren Threads: die ersten zwei Dokumente dürfen den Index nicht beide anlegen
        try (ExecutorService threads = Executors.newFixedThreadPool(4)) {
            List<Future<?>> calls = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                calls.add(threads.submit(() -> searchIndex.index(JOB, "Hello World")));
            }
            for (Future<?> call : calls) {
                call.get();
            }
        }

        verify(indexOperations).createWithMapping();
        verify(operations, times(4)).save(new IndexedDocument(10L, 1L, "Mietvertrag", "Hello World"));
    }

    @Test
    void index_doesNotCreateIndex_whenItAlreadyExists() {
        when(indexOperations.exists()).thenReturn(true);

        searchIndex.index(JOB, "Hello World");

        verify(indexOperations, never()).createWithMapping();
        verify(operations).save(new IndexedDocument(10L, 1L, "Mietvertrag", "Hello World"));
    }

    @Test
    void index_throwsSearchIndexException_whenElasticsearchIsDown() {
        DataAccessResourceFailureException down = new DataAccessResourceFailureException("Connection refused");
        when(indexOperations.exists()).thenThrow(down);

        assertThatThrownBy(() -> searchIndex.index(JOB, "Hello World"))
                .isInstanceOf(SearchIndexException.class)
                .hasMessageContaining("document 10")
                .hasCause(down);
        verify(operations, never()).save(any(IndexedDocument.class));
    }
}
