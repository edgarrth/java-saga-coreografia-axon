package com.edgarrt.poc.payments.infrastructure.messaging;

import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@ProcessingGroup("kafka-domain-event-publisher")
public class KafkaDomainEventPublisher {
    private final KafkaTemplate<String, Object> kafkaTemplate;

    public KafkaDomainEventPublisher(KafkaTemplate<String, Object> kafkaTemplate) { this.kafkaTemplate = kafkaTemplate; }

    @EventHandler
    public void publish(Object event) {
        String eventType = event.getClass().getSimpleName();
        kafkaTemplate.send("payment-domain-events", eventType, Map.of("eventType", eventType, "payload", event));
    }
}
