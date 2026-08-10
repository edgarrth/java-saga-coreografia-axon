package com.edgarrt.poc.payments.domain.event;

public record PaymentFailedEvent(String paymentId, String reason) implements PaymentDomainEvent {}
