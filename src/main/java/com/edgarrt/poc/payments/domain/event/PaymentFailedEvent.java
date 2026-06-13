package com.edgarrt.poc.payments.domain.event;

import java.math.BigDecimal;

public record PaymentFailedEvent(String paymentId, String reason) {}
