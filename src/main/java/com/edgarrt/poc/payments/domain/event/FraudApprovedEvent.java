package com.edgarrt.poc.payments.domain.event;

import java.math.BigDecimal;

public record FraudApprovedEvent(String paymentId, String reservationId, String score) {}
