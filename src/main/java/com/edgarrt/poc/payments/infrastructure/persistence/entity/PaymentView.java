package com.edgarrt.poc.payments.infrastructure.persistence.entity;

import com.edgarrt.poc.payments.domain.model.PaymentStatus;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "payment_view")
public class PaymentView {
    @Id
    private String paymentId;
    private String customerId;
    private BigDecimal amount;
    private String currency;
    @Enumerated(EnumType.STRING)
    private PaymentStatus status;
    private String reservationId;
    private String settlementId;
    private String failureReason;
    private Instant createdAt;
    private Instant updatedAt;

    protected PaymentView() {}

    public PaymentView(String paymentId, String customerId, BigDecimal amount, String currency) {
        this.paymentId = paymentId;
        this.customerId = customerId;
        this.amount = amount;
        this.currency = currency;
        this.status = PaymentStatus.CREATED;
        this.createdAt = Instant.now();
        this.updatedAt = Instant.now();
    }

    public void markFundsReserved(String reservationId) { this.reservationId = reservationId; this.status = PaymentStatus.FUNDS_RESERVED; touch(); }
    public void markFundsReleased(String reason) { this.status = PaymentStatus.FUNDS_RELEASED; this.failureReason = reason; touch(); }
    public void markFraudApproved() { this.status = PaymentStatus.FRAUD_APPROVED; touch(); }
    public void markFraudRejected(String reason) { this.status = PaymentStatus.FRAUD_REJECTED; this.failureReason = reason; touch(); }
    public void markSettled(String settlementId) { this.status = PaymentStatus.SETTLED; this.settlementId = settlementId; touch(); }
    public void markCancelled(String reason) { this.status = PaymentStatus.CANCELLED; this.failureReason = reason; touch(); }
    public void markFailed(String reason) { this.status = PaymentStatus.FAILED; this.failureReason = reason; touch(); }
    private void touch() { this.updatedAt = Instant.now(); }

    public String getPaymentId() { return paymentId; }
    public String getCustomerId() { return customerId; }
    public BigDecimal getAmount() { return amount; }
    public String getCurrency() { return currency; }
    public PaymentStatus getStatus() { return status; }
    public String getReservationId() { return reservationId; }
    public String getSettlementId() { return settlementId; }
    public String getFailureReason() { return failureReason; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
