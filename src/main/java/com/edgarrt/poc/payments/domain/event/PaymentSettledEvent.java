package com.edgarrt.poc.payments.domain.event;

import java.math.BigDecimal;

public record PaymentSettledEvent(String paymentId, String settlementId) {}
