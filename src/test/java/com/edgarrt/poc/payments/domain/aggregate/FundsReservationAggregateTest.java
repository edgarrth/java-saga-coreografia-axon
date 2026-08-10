package com.edgarrt.poc.payments.domain.aggregate;

import com.edgarrt.poc.payments.application.command.ReleaseFundsCommand;
import com.edgarrt.poc.payments.application.command.ReserveFundsCommand;
import com.edgarrt.poc.payments.domain.exception.InsufficientFundsException;
import com.edgarrt.poc.payments.domain.event.FundsReleasedEvent;
import com.edgarrt.poc.payments.domain.event.FundsReservedEvent;
import org.axonframework.test.aggregate.AggregateTestFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

class FundsReservationAggregateTest {
    private AggregateTestFixture<FundsReservationAggregate> fixture;

    @BeforeEach
    void setUp() {
        fixture = new AggregateTestFixture<>(FundsReservationAggregate.class);
    }

    @Test
    void reservesFundsWithinDemoLimit() {
        fixture.givenNoPriorActivity()
                .when(new ReserveFundsCommand("res-pay-1", "pay-1", "cus-001", new BigDecimal("250.00"), "PEN"))
                .expectSuccessfulHandlerExecution()
                .expectEvents(new FundsReservedEvent("res-pay-1", "pay-1", "cus-001", new BigDecimal("250.00"), "PEN"));
    }

    @Test
    void rejectsReservationAboveDemoLimit() {
        fixture.givenNoPriorActivity()
                .when(new ReserveFundsCommand("res-pay-1", "pay-1", "cus-001", new BigDecimal("5500.00"), "PEN"))
                .expectException(InsufficientFundsException.class)
                .expectNoEvents();
    }

    @Test
    void releasesReservedFunds() {
        fixture.given(new FundsReservedEvent("res-pay-1", "pay-1", "cus-001", new BigDecimal("1500.00"), "PEN"))
                .when(new ReleaseFundsCommand("res-pay-1", "pay-1", "fraud rejected"))
                .expectSuccessfulHandlerExecution()
                .expectEvents(new FundsReleasedEvent("res-pay-1", "pay-1", "fraud rejected"));
    }
}
