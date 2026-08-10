package com.edgarrt.poc.payments.domain.event;

public record FraudApprovedEvent(String paymentId, String reservationId, String score) implements PaymentDomainEvent {}
