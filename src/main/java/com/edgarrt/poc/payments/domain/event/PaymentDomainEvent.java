package com.edgarrt.poc.payments.domain.event;

/**
 * Marker contract for domain events that belong to a payment flow.
 *
 * <p>The payment id is used as the Kafka message key so every event for the
 * same payment is routed to the same partition and keeps per-payment order.</p>
 */
public interface PaymentDomainEvent {
    String paymentId();
}
