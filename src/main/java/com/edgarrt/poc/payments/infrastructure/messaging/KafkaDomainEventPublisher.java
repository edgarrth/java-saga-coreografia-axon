package com.edgarrt.poc.payments.infrastructure.messaging;

import com.edgarrt.poc.payments.domain.event.PaymentDomainEvent;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@ConditionalOnProperty(name = "app.kafka.domain-events.enabled", havingValue = "true", matchIfMissing = true)
@ProcessingGroup("kafka-domain-event-publisher")
public class KafkaDomainEventPublisher {
    private static final String TOPIC = "payment-domain-events";

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public KafkaDomainEventPublisher(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    @EventHandler
    public void publish(PaymentDomainEvent event) {
        String eventType = event.getClass().getSimpleName();
        Map<String, Object> envelope = Map.of(
                "paymentId", event.paymentId(),
                "eventType", eventType,
                "payload", event
        );

        // paymentId is the key: all events for one payment go to the same Kafka partition.
        // Waiting for the future makes publication failures visible to the Axon tracking
        // processor so its token is not advanced as if the event had been published.
        kafkaTemplate.send(TOPIC, event.paymentId(), envelope).join();
    }
}
