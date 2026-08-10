package com.edgarrt.poc.payments.application.command;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

public record FailPaymentCommand(@TargetAggregateIdentifier String paymentId, String reason) {}
