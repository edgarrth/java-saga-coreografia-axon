package com.edgarrt.poc.payments.domain.event;

import java.math.BigDecimal;

public record PaymentFundsReservedEvent(String paymentId, String reservationId, String customerId, BigDecimal amount, String currency) implements PaymentDomainEvent {}
