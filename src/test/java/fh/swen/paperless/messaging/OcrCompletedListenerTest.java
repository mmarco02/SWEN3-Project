package fh.swen.paperless.messaging;

import fh.swen.paperless.exception.NotFoundException;
import fh.swen.paperless.service.DocumentService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OcrCompletedListenerTest {

    @Mock
    private DocumentService documentService;

    @InjectMocks
    private OcrCompletedListener listener;

    private final LocalDateTime completedAt = LocalDateTime.of(2026, 12, 9, 16, 0);

    @Test
    void onOcrCompleted_storesTextOnDocument() {
        listener.onOcrCompleted(new DocumentOcrCompletedEvent(10L, "Hello World", completedAt));

        verify(documentService).saveContent(10L, "Hello World");
    }

    @Test
    void onOcrCompleted_storesEmptyText() {
        // leeres Ergebnis (z. B. Foto ohne Text) ist gültig: OCR ist fertig, es wurde nur nichts erkannt
        listener.onOcrCompleted(new DocumentOcrCompletedEvent(10L, "", completedAt));

        verify(documentService).saveContent(10L, "");
    }

    @Test
    void onOcrCompleted_rejectsMessage_whenDocumentIdMissing() {
        assertThatThrownBy(() -> listener.onOcrCompleted(new DocumentOcrCompletedEvent(null, "Hello", completedAt)))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);

        verifyNoInteractions(documentService);
    }

    @Test
    void onOcrCompleted_rejectsMessage_whenTextMissing() {
        assertThatThrownBy(() -> listener.onOcrCompleted(new DocumentOcrCompletedEvent(10L, null, completedAt)))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);

        verifyNoInteractions(documentService);
    }

    @Test
    void onOcrCompleted_discardsText_whenDocumentWasDeleted() {
        // Dokument wurde während der OCR gelöscht: kein Fehler, die Message ist damit erledigt
        when(documentService.saveContent(10L, "Hello World")).thenThrow(new NotFoundException("Document 10 not found"));

        assertThatCode(() -> listener.onOcrCompleted(new DocumentOcrCompletedEvent(10L, "Hello World", completedAt)))
                .doesNotThrowAnyException();
    }
}
