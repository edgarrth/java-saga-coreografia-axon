package com.edgarrt.poc.payments.application.command;

import org.axonframework.modelling.command.TargetAggregateIdentifier;
import java.math.BigDecimal;

public record SettlePaymentCommand(@TargetAggregateIdentifier String paymentId, String reservationId, String customerId, BigDecimal amount, String currency) {}
