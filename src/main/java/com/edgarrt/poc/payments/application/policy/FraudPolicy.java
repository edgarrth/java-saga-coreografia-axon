package com.edgarrt.poc.payments.application.policy;

import com.edgarrt.poc.payments.application.command.MarkFraudApprovedCommand;
import com.edgarrt.poc.payments.application.command.MarkFraudRejectedCommand;
import com.edgarrt.poc.payments.domain.event.PaymentFundsReservedEvent;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
@ProcessingGroup("fraud-policy")
public class FraudPolicy {
    private final CommandGateway commandGateway;

    public FraudPolicy(CommandGateway commandGateway) { this.commandGateway = commandGateway; }

    @EventHandler
    public void on(PaymentFundsReservedEvent event) {
        if (event.amount().compareTo(new BigDecimal("1000")) <= 0) {
            commandGateway.sendAndWait(new MarkFraudApprovedCommand(event.paymentId(), event.reservationId(), "LOW_RISK"));
        } else {
            commandGateway.sendAndWait(new MarkFraudRejectedCommand(event.paymentId(), event.reservationId(), "Amount exceeds demo fraud threshold"));
        }
    }
}
