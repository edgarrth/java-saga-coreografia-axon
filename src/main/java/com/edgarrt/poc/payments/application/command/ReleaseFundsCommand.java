package com.edgarrt.poc.payments.application.command;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

public record ReleaseFundsCommand(@TargetAggregateIdentifier String reservationId, String paymentId, String reason) {}
