package com.edgarrt.poc.payments.application.command;

import org.axonframework.modelling.command.TargetAggregateIdentifier;
import java.math.BigDecimal;

public record ReleaseFundsCommand(@TargetAggregateIdentifier String reservationId, String paymentId, String reason) {}
