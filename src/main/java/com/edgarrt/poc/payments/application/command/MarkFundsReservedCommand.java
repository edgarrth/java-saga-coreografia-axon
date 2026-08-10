package com.edgarrt.poc.payments.application.command;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

public record MarkFundsReservedCommand(@TargetAggregateIdentifier String paymentId, String reservationId) {}
