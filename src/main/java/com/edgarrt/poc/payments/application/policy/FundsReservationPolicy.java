package com.edgarrt.poc.payments.application.policy;

import com.edgarrt.poc.payments.application.command.FailPaymentCommand;
import com.edgarrt.poc.payments.application.command.ReserveFundsCommand;
import com.edgarrt.poc.payments.domain.exception.InsufficientFundsException;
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
        try {
            commandGateway.sendAndWait(new ReserveFundsCommand(
                    reservationId, event.paymentId(), event.customerId(), event.amount(), event.currency()));
        } catch (RuntimeException ex) {
            Throwable root = rootCause(ex);
            if (root instanceof InsufficientFundsException) {
                commandGateway.sendAndWait(new FailPaymentCommand(
                        event.paymentId(), "Funds reservation failed: " + rootMessage(root)));
                return;
            }
            throw ex;
        }
    }

    private Throwable rootCause(Throwable throwable) {
        Throwable current = throwable;
        while (current.getCause() != null) {
            current = current.getCause();
        }
        return current;
    }

    private String rootMessage(Throwable throwable) {
        return throwable.getMessage() == null ? throwable.getClass().getSimpleName() : throwable.getMessage();
    }
}
