package com.edgarrt.poc.payments.domain.aggregate;

import com.edgarrt.poc.payments.application.command.ReleaseFundsCommand;
import com.edgarrt.poc.payments.application.command.ReserveFundsCommand;
import com.edgarrt.poc.payments.domain.exception.InsufficientFundsException;
import com.edgarrt.poc.payments.domain.event.FundsReleasedEvent;
import com.edgarrt.poc.payments.domain.event.FundsReservedEvent;
import com.edgarrt.poc.payments.domain.model.FundsStatus;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.modelling.command.AggregateLifecycle;
import org.axonframework.spring.stereotype.Aggregate;

import java.math.BigDecimal;

@Aggregate
public class FundsReservationAggregate {
    @AggregateIdentifier
    private String reservationId;
    private String paymentId;
    private FundsStatus status;

    protected FundsReservationAggregate() {}

    @CommandHandler
    public FundsReservationAggregate(ReserveFundsCommand command) {
        if (command.amount() == null || command.amount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Reservation amount must be positive");
        }
        if (command.amount().compareTo(new BigDecimal("5000")) > 0) {
            throw new InsufficientFundsException("Insufficient available balance for demo customer");
        }
        AggregateLifecycle.apply(new FundsReservedEvent(
                command.reservationId(), command.paymentId(), command.customerId(), command.amount(), command.currency()));
    }

    @CommandHandler
    public void handle(ReleaseFundsCommand command) {
        if (status == FundsStatus.RELEASED) return;
        if (status != FundsStatus.RESERVED) {
            throw new IllegalStateException("Funds can only be released from RESERVED. Current status: " + status);
        }
        AggregateLifecycle.apply(new FundsReleasedEvent(command.reservationId(), command.paymentId(), command.reason()));
    }

    @EventSourcingHandler
    public void on(FundsReservedEvent event) {
        this.reservationId = event.reservationId();
        this.paymentId = event.paymentId();
        this.status = FundsStatus.RESERVED;
    }

    @EventSourcingHandler
    public void on(FundsReleasedEvent event) { this.status = FundsStatus.RELEASED; }
}
