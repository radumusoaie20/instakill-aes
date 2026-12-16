package com.instakill.interaction.domain.event;

import com.instakill.interaction.domain.DomainEventPublisher;
import com.instakill.interaction.domain.LikeCreatedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Publishes interaction domain events to RabbitMQ without coupling callers to notification delivery.
 */
@Component
@ConditionalOnProperty(name = "instakill.rabbitmq.enabled", havingValue = "true", matchIfMissing = true)
public class RabbitMqDomainEventPublisher implements DomainEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(RabbitMqDomainEventPublisher.class);

    private final RabbitTemplate rabbitTemplate;
    private final String likeEventsQueue;

    public RabbitMqDomainEventPublisher(
            RabbitTemplate rabbitTemplate,
            @Value("${instakill.rabbitmq.queues.like-events:like_events}") String likeEventsQueue
    ) {
        this.rabbitTemplate = rabbitTemplate;
        this.likeEventsQueue = likeEventsQueue;
    }

    @Override
    public void publish(Object event) {
        if (event == null) {
            return;
        }
        if (event instanceof LikeCreatedEvent likeCreatedEvent) {
            try {
                rabbitTemplate.convertAndSend(likeEventsQueue, likeCreatedEvent);
                log.debug("Published LikeCreatedEvent to queue '{}' for post {} and user {}",
                        likeEventsQueue, likeCreatedEvent.postId(), likeCreatedEvent.userId());
            } catch (Exception e) {
                // Keep the like operation resilient even if RabbitMQ is temporarily unreachable.
                log.error("Failed to publish LikeCreatedEvent to queue '{}' for post {} and user {}",
                        likeEventsQueue, likeCreatedEvent.postId(), likeCreatedEvent.userId(), e);
            }
            return;
        }
        log.debug("Ignoring unsupported domain event type: {}", event.getClass().getName());
    }
}
