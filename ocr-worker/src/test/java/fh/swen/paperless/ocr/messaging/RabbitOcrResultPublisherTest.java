package fh.swen.paperless.ocr.messaging;

import fh.swen.paperless.ocr.config.MessagingProperties;
import fh.swen.paperless.ocr.exception.MessagePublishException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.net.ConnectException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class RabbitOcrResultPublisherTest {

    @Mock
    private RabbitTemplate rabbitTemplate;

    private RabbitOcrResultPublisher publisher;

    @BeforeEach
    void setUp() {
        MessagingProperties properties = new MessagingProperties("paperless.documents", "document.uploaded",
                "paperless.ocr", "paperless.ocr.dlq", "document.ocr-completed");
        publisher = new RabbitOcrResultPublisher(rabbitTemplate, properties);
    }

    @Test
    void publishOcrCompleted_sendsEventToExchangeWithRoutingKey() {
        publisher.publishOcrCompleted(10L, "Hello World");

        ArgumentCaptor<DocumentOcrCompletedEvent> event = ArgumentCaptor.forClass(DocumentOcrCompletedEvent.class);
        verify(rabbitTemplate).convertAndSend(eq("paperless.documents"), eq("document.ocr-completed"), event.capture());
        assertThat(event.getValue().documentId()).isEqualTo(10L);
        assertThat(event.getValue().text()).isEqualTo("Hello World");
        assertThat(event.getValue().completedAt()).isNotNull();
    }

    @Test
    void publishOcrCompleted_throwsMessagePublishException_whenBrokerDown() {
        AmqpConnectException brokerDown = new AmqpConnectException(new ConnectException("Connection refused"));
        doThrow(brokerDown).when(rabbitTemplate).convertAndSend(anyString(), anyString(), any(Object.class));

        assertThatThrownBy(() -> publisher.publishOcrCompleted(10L, "Hello World"))
                .isInstanceOf(MessagePublishException.class)
                .hasCause(brokerDown);
    }
}
