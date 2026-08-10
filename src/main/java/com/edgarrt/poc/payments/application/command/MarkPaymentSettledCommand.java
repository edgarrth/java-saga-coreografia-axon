package com.edgarrt.poc.payments.application.command;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

public record MarkPaymentSettledCommand(@TargetAggregateIdentifier String paymentId, String settlementId) {}
