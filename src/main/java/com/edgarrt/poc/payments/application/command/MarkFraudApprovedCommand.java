package com.edgarrt.poc.payments.application.command;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

public record MarkFraudApprovedCommand(@TargetAggregateIdentifier String paymentId, String reservationId, String score) {}
