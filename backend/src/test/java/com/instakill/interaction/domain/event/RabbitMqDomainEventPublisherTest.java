package com.instakill.interaction.domain.event;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.instakill.infrastructure.config.RabbitMqConfig;
import com.instakill.interaction.domain.LikeCreatedEvent;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.MessageConverter;

import java.net.ConnectException;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class RabbitMqDomainEventPublisherTest {

    private final RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
    private final RabbitMqDomainEventPublisher publisher =
            new RabbitMqDomainEventPublisher(rabbitTemplate, "like_events");

    @Test
    void publishesLikeCreatedEventToConfiguredQueue() {
        LikeCreatedEvent event = new LikeCreatedEvent(
                UUID.randomUUID(),
                UUID.randomUUID(),
                Instant.parse("2026-12-16T16:30:00Z")
        );

        publisher.publish(event);

        verify(rabbitTemplate).convertAndSend("like_events", event);
    }

    @Test
    void doesNotThrowWhenRabbitMqIsUnavailable() {
        LikeCreatedEvent event = new LikeCreatedEvent(
                UUID.randomUUID(),
                UUID.randomUUID(),
                Instant.now()
        );
        doThrow(new AmqpConnectException(new ConnectException("Connection refused")))
                .when(rabbitTemplate).convertAndSend("like_events", event);

        assertThatCode(() -> publisher.publish(event)).doesNotThrowAnyException();
    }

    @Test
    void ignoresNullAndUnsupportedEvents() {
        publisher.publish(null);
        publisher.publish("unsupported-event");

        verifyNoInteractions(rabbitTemplate);
    }

    @Test
    void rabbitMqConfigDeclaresDurableQueueAndSerializesLikeCreatedEventAsJson() throws Exception {
        RabbitMqConfig config = new RabbitMqConfig();
        Queue queue = config.likeEventsQueue("like_events");
        assertThat(queue.getName()).isEqualTo("like_events");
        assertThat(queue.isDurable()).isTrue();

        ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
        MessageConverter converter = config.jacksonMessageConverter(mapper);

        UUID postId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Instant occurredAt = Instant.parse("2026-12-16T16:30:00Z");
        Message message = converter.toMessage(new LikeCreatedEvent(postId, userId, occurredAt), new MessageProperties());

        JsonNode json = mapper.readTree(message.getBody());
        assertThat(json.get("postId").asText()).isEqualTo(postId.toString());
        assertThat(json.get("userId").asText()).isEqualTo(userId.toString());
        assertThat(json.hasNonNull("occurredAt")).isTrue();
    }
}
