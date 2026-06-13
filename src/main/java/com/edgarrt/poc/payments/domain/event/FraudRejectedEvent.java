package com.edgarrt.poc.payments.domain.event;

import java.math.BigDecimal;

public record FraudRejectedEvent(String paymentId, String reservationId, String reason) {}
