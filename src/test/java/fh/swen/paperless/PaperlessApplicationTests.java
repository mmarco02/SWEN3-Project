package fh.swen.paperless;

import fh.swen.paperless.messaging.DocumentOcrCompletedEvent;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class PaperlessApplicationTests {

    @Autowired
    private MessageConverter messageConverter;

    @Test
    void contextLoads() {
    }

    @Test
    void messageConverter_readsJsonFromOcrWorker() {
        // so kommt die Message vom OCR-Worker an: JSON + Typ-Header mit der Klasse aus dem Worker-Projekt
        String json = """
                {"documentId":10,"text":"Hello World","completedAt":"2026-12-09T16:00:00"}
                """;
        MessageProperties properties = new MessageProperties();
        properties.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        properties.setHeader("__TypeId__", "fh.swen.paperless.ocr.messaging.DocumentOcrCompletedEvent");
        // setzt Spring beim @RabbitListener aus dem Parametertyp der Listener-Methode
        properties.setInferredArgumentType(DocumentOcrCompletedEvent.class);
        Message message = new Message(json.getBytes(StandardCharsets.UTF_8), properties);

        Object converted = messageConverter.fromMessage(message);

        assertThat(converted).isEqualTo(
                new DocumentOcrCompletedEvent(10L, "Hello World", LocalDateTime.of(2026, 12, 9, 16, 0)));
    }
}
