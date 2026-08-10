package com.edgarrt.poc.payments.application.command;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

public record MarkFraudRejectedCommand(@TargetAggregateIdentifier String paymentId, String reservationId, String reason) {}
