package com.edgarrt.poc.payments.domain.event;

import java.math.BigDecimal;

public record FundsReleasedEvent(String reservationId, String paymentId, String reason) {}
