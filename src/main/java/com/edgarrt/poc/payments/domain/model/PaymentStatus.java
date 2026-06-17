package com.edgarrt.poc.payments.domain.model;

public enum PaymentStatus {
    CREATED,
    FUNDS_RESERVED,
    FUNDS_RELEASED,
    FRAUD_APPROVED,
    FRAUD_REJECTED,
    SETTLED,
    CANCELLED,
    FAILED
}
