package com.edgarrt.poc.payments.application.policy;

import com.edgarrt.poc.payments.application.command.MarkPaymentSettledCommand;
import com.edgarrt.poc.payments.domain.event.FraudApprovedEvent;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@ProcessingGroup("settlement-policy")
public class SettlementPolicy {
    private final CommandGateway commandGateway;

    public SettlementPolicy(CommandGateway commandGateway) { this.commandGateway = commandGateway; }

    @EventHandler
    public void on(FraudApprovedEvent event) {
        String settlementId = "stl-" + UUID.randomUUID();
        commandGateway.sendAndWait(new MarkPaymentSettledCommand(event.paymentId(), settlementId));
    }
}
