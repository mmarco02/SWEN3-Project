package fh.swen.paperless.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

/**
 * RabbitMQ topology: all events go through one topic exchange, every receiver has its own queue
 * bound to it: the OCR worker gets "document.uploaded", this application gets "document.ocr-completed".
 * Messages a receiver cannot process are moved to its dead letter queue instead of being redelivered forever.
 * <p>
 * Declared here and in the OCR worker, so it exists no matter which application starts first.
 * The declarations are sent as soon as the listener connects; if RabbitMQ is down, the app starts anyway
 * and the listener keeps retrying in the background.
 */
@Configuration
@EnableConfigurationProperties(MessagingProperties.class)
public class RabbitConfig {

    @Bean
    public TopicExchange documentExchange(MessagingProperties properties) {
        return new TopicExchange(properties.exchange());
    }

    @Bean
    public Queue ocrQueue(MessagingProperties properties) {
        return QueueBuilder.durable(properties.ocrQueue())
                .deadLetterExchange("")   // default exchange routes by queue name
                .deadLetterRoutingKey(properties.ocrDeadLetterQueue())
                .build();
    }

    @Bean
    public Queue ocrDeadLetterQueue(MessagingProperties properties) {
        return QueueBuilder.durable(properties.ocrDeadLetterQueue()).build();
    }

    @Bean
    public Binding ocrQueueBinding(Queue ocrQueue, TopicExchange documentExchange, MessagingProperties properties) {
        return BindingBuilder.bind(ocrQueue).to(documentExchange).with(properties.documentUploadedRoutingKey());
    }

    // results from the OCR worker; this application declares its own queue, like every receiver
    @Bean
    public Queue ocrCompletedQueue(MessagingProperties properties) {
        return QueueBuilder.durable(properties.ocrCompletedQueue())
                .deadLetterExchange("")
                .deadLetterRoutingKey(properties.ocrCompletedDeadLetterQueue())
                .build();
    }

    @Bean
    public Queue ocrCompletedDeadLetterQueue(MessagingProperties properties) {
        return QueueBuilder.durable(properties.ocrCompletedDeadLetterQueue()).build();
    }

    @Bean
    public Binding ocrCompletedQueueBinding(Queue ocrCompletedQueue, TopicExchange documentExchange,
                                            MessagingProperties properties) {
        return BindingBuilder.bind(ocrCompletedQueue).to(documentExchange).with(properties.ocrCompletedRoutingKey());
    }

    // messages are sent as JSON, so the workers don't depend on Java classes of this application;
    // incoming messages carry the worker's class name in the type header, it is ignored and the JSON
    // is converted into the parameter type of the listener method instead
    @Bean
    public MessageConverter jsonMessageConverter(JsonMapper jsonMapper) {
        JacksonJsonMessageConverter converter = new JacksonJsonMessageConverter(jsonMapper);
        converter.setAlwaysConvertToInferredType(true);
        return converter;
    }
}
