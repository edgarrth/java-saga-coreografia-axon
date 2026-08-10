package com.edgarrt.poc.payments.domain.event;

public record PaymentSettledEvent(String paymentId, String settlementId) implements PaymentDomainEvent {}
