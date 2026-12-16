package com.instakill.interaction.domain.event;

import com.instakill.interaction.domain.DomainEventPublisher;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "instakill.rabbitmq.enabled", havingValue = "false")
public class NoOpDomainEventPublisher implements DomainEventPublisher {

    @Override
    public void publish(Object event) {
        // No operation
    }
}
