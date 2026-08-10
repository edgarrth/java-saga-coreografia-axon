package com.edgarrt.poc.payments.domain.event;

public record FundsReleasedEvent(String reservationId, String paymentId, String reason) implements PaymentDomainEvent {}
