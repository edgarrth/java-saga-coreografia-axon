package com.edgarrt.poc.payments.application.policy;

import com.edgarrt.poc.payments.application.command.MarkFundsReservedCommand;
import com.edgarrt.poc.payments.domain.event.FundsReservedEvent;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Component;

@Component
@ProcessingGroup("payment-policy")
public class PaymentFundsPolicy {
    private final CommandGateway commandGateway;

    public PaymentFundsPolicy(CommandGateway commandGateway) { this.commandGateway = commandGateway; }

    @EventHandler
    public void on(FundsReservedEvent event) {
        commandGateway.sendAndWait(new MarkFundsReservedCommand(event.paymentId(), event.reservationId()));
    }
}
