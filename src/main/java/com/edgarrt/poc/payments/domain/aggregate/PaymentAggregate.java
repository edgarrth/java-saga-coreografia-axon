package com.edgarrt.poc.payments.domain.aggregate;

import com.edgarrt.poc.payments.application.command.*;
import com.edgarrt.poc.payments.domain.event.*;
import com.edgarrt.poc.payments.domain.model.PaymentStatus;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.modelling.command.AggregateLifecycle;
import org.axonframework.spring.stereotype.Aggregate;

import java.math.BigDecimal;

@Aggregate
public class PaymentAggregate {
    @AggregateIdentifier
    private String paymentId;
    private String customerId;
    private BigDecimal amount;
    private String currency;
    private String reservationId;
    private PaymentStatus status;

    protected PaymentAggregate() {}

    @CommandHandler
    public PaymentAggregate(CreatePaymentCommand command) {
        if (command.amount() == null || command.amount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Payment amount must be positive");
        }
        if (command.customerId() == null || command.customerId().isBlank()) {
            throw new IllegalArgumentException("Customer id is required");
        }
        if (command.currency() == null || command.currency().isBlank()) {
            throw new IllegalArgumentException("Currency is required");
        }
        AggregateLifecycle.apply(new PaymentCreatedEvent(
                command.paymentId(), command.customerId(), command.amount(), command.currency()));
    }

    @CommandHandler
    public void handle(MarkFundsReservedCommand command) {
        requireStatus(PaymentStatus.CREATED, "Funds can only be marked as reserved from CREATED");
        AggregateLifecycle.apply(new PaymentFundsReservedEvent(paymentId, command.reservationId(), customerId, amount, currency));
    }

    @CommandHandler
    public void handle(MarkFraudApprovedCommand command) {
        requireStatus(PaymentStatus.FUNDS_RESERVED, "Fraud approval requires reserved funds");
        AggregateLifecycle.apply(new FraudApprovedEvent(paymentId, command.reservationId(), command.score()));
    }

    @CommandHandler
    public void handle(MarkFraudRejectedCommand command) {
        requireStatus(PaymentStatus.FUNDS_RESERVED, "Fraud rejection requires reserved funds");
        AggregateLifecycle.apply(new FraudRejectedEvent(paymentId, command.reservationId(), command.reason()));
    }

    @CommandHandler
    public void handle(MarkPaymentSettledCommand command) {
        requireStatus(PaymentStatus.FRAUD_APPROVED, "Settlement requires fraud approval");
        AggregateLifecycle.apply(new PaymentSettledEvent(paymentId, command.settlementId()));
    }

    @CommandHandler
    public void handle(CancelPaymentCommand command) {
        if (status == PaymentStatus.CANCELLED) return;
        if (status == PaymentStatus.SETTLED) {
            throw new IllegalStateException("Settled payments require a refund/reversal flow, not cancellation");
        }
        AggregateLifecycle.apply(new PaymentCancelledEvent(paymentId, command.reason()));
    }

    @CommandHandler
    public void handle(FailPaymentCommand command) {
        if (status == PaymentStatus.FAILED) return;
        if (status == PaymentStatus.SETTLED) {
            throw new IllegalStateException("A settled payment cannot be failed");
        }
        AggregateLifecycle.apply(new PaymentFailedEvent(paymentId, command.reason()));
    }

    @EventSourcingHandler
    public void on(PaymentCreatedEvent event) {
        this.paymentId = event.paymentId();
        this.customerId = event.customerId();
        this.amount = event.amount();
        this.currency = event.currency();
        this.status = PaymentStatus.CREATED;
    }

    @EventSourcingHandler
    public void on(PaymentFundsReservedEvent event) {
        this.reservationId = event.reservationId();
        this.status = PaymentStatus.FUNDS_RESERVED;
    }

    @EventSourcingHandler
    public void on(FraudApprovedEvent event) { this.status = PaymentStatus.FRAUD_APPROVED; }
    @EventSourcingHandler
    public void on(FraudRejectedEvent event) { this.status = PaymentStatus.FRAUD_REJECTED; }
    @EventSourcingHandler
    public void on(PaymentSettledEvent event) { this.status = PaymentStatus.SETTLED; }
    @EventSourcingHandler
    public void on(PaymentCancelledEvent event) { this.status = PaymentStatus.CANCELLED; }
    @EventSourcingHandler
    public void on(PaymentFailedEvent event) { this.status = PaymentStatus.FAILED; }

    private void requireStatus(PaymentStatus expected, String message) {
        if (this.status != expected) throw new IllegalStateException(message + ". Current status: " + status);
    }
}
