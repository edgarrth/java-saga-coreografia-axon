package com.edgarrt.poc.payments.domain.aggregate;

import com.edgarrt.poc.payments.application.command.CancelPaymentCommand;
import com.edgarrt.poc.payments.application.command.CreatePaymentCommand;
import com.edgarrt.poc.payments.application.command.MarkFraudApprovedCommand;
import com.edgarrt.poc.payments.application.command.MarkPaymentSettledCommand;
import com.edgarrt.poc.payments.domain.event.FraudApprovedEvent;
import com.edgarrt.poc.payments.domain.event.PaymentCancelledEvent;
import com.edgarrt.poc.payments.domain.event.PaymentCreatedEvent;
import com.edgarrt.poc.payments.domain.event.PaymentFundsReservedEvent;
import com.edgarrt.poc.payments.domain.event.PaymentSettledEvent;
import org.axonframework.test.aggregate.AggregateTestFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

class PaymentAggregateTest {
    private AggregateTestFixture<PaymentAggregate> fixture;

    @BeforeEach
    void setUp() {
        fixture = new AggregateTestFixture<>(PaymentAggregate.class);
    }

    @Test
    void createsPayment() {
        fixture.givenNoPriorActivity()
                .when(new CreatePaymentCommand("pay-1", "cus-001", new BigDecimal("250.00"), "PEN"))
                .expectSuccessfulHandlerExecution()
                .expectEvents(new PaymentCreatedEvent("pay-1", "cus-001", new BigDecimal("250.00"), "PEN"));
    }

    @Test
    void completesApprovedPayment() {
        fixture.given(
                        new PaymentCreatedEvent("pay-1", "cus-001", new BigDecimal("250.00"), "PEN"),
                        new PaymentFundsReservedEvent("pay-1", "res-pay-1", "cus-001", new BigDecimal("250.00"), "PEN"),
                        new FraudApprovedEvent("pay-1", "res-pay-1", "LOW_RISK"))
                .when(new MarkPaymentSettledCommand("pay-1", "stl-1"))
                .expectSuccessfulHandlerExecution()
                .expectEvents(new PaymentSettledEvent("pay-1", "stl-1"));
    }

    @Test
    void rejectsOutOfOrderFraudApproval() {
        fixture.given(new PaymentCreatedEvent("pay-1", "cus-001", new BigDecimal("250.00"), "PEN"))
                .when(new MarkFraudApprovedCommand("pay-1", "res-pay-1", "LOW_RISK"))
                .expectException(IllegalStateException.class)
                .expectNoEvents();
    }

    @Test
    void cancellationIsIdempotent() {
        fixture.given(
                        new PaymentCreatedEvent("pay-1", "cus-001", new BigDecimal("1500.00"), "PEN"),
                        new PaymentCancelledEvent("pay-1", "rejected"))
                .when(new CancelPaymentCommand("pay-1", "rejected again"))
                .expectSuccessfulHandlerExecution()
                .expectNoEvents();
    }
}
