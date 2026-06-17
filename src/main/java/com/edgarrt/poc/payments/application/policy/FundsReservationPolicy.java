package com.edgarrt.poc.payments.application.policy;

import com.edgarrt.poc.payments.application.command.ReserveFundsCommand;
import com.edgarrt.poc.payments.domain.event.PaymentCreatedEvent;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Component;

@Component
@ProcessingGroup("funds-policy")
public class FundsReservationPolicy {
    private final CommandGateway commandGateway;

    public FundsReservationPolicy(CommandGateway commandGateway) { this.commandGateway = commandGateway; }

    @EventHandler
    public void on(PaymentCreatedEvent event) {
        String reservationId = "res-" + event.paymentId();
        commandGateway.send(new ReserveFundsCommand(
                reservationId, event.paymentId(), event.customerId(), event.amount(), event.currency()));
    }
}
