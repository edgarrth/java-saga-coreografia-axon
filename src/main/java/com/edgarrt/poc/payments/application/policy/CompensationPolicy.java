package com.edgarrt.poc.payments.application.policy;

import com.edgarrt.poc.payments.application.command.CancelPaymentCommand;
import com.edgarrt.poc.payments.application.command.ReleaseFundsCommand;
import com.edgarrt.poc.payments.domain.event.FraudRejectedEvent;
import com.edgarrt.poc.payments.domain.event.FundsReleasedEvent;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Component;

@Component
@ProcessingGroup("compensation-policy")
public class CompensationPolicy {
    private final CommandGateway commandGateway;

    public CompensationPolicy(CommandGateway commandGateway) { this.commandGateway = commandGateway; }

    @EventHandler
    public void on(FraudRejectedEvent event) {
        commandGateway.sendAndWait(new ReleaseFundsCommand(event.reservationId(), event.paymentId(), event.reason()));
    }

    @EventHandler
    public void on(FundsReleasedEvent event) {
        commandGateway.sendAndWait(new CancelPaymentCommand(event.paymentId(), "Funds released after rejection: " + event.reason()));
    }
}
