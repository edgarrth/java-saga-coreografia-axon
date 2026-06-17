package com.edgarrt.poc.payments.domain.event;

import java.math.BigDecimal;

public record PaymentCancelledEvent(String paymentId, String reason) {}
