package com.edgarrt.poc.payments.application.command;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

public record CancelPaymentCommand(@TargetAggregateIdentifier String paymentId, String reason) {}
