package com.edgarrt.poc.payments.infrastructure.rest;

import com.edgarrt.poc.payments.application.command.CreatePaymentCommand;
import com.edgarrt.poc.payments.infrastructure.rest.dto.CreatePaymentRequest;
import com.edgarrt.poc.payments.infrastructure.rest.dto.CreatePaymentResponse;
import jakarta.validation.Valid;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@RestController
@RequestMapping("/payments/v1/payments")
public class PaymentCommandController {
    private final CommandGateway commandGateway;

    public PaymentCommandController(CommandGateway commandGateway) { this.commandGateway = commandGateway; }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public CompletableFuture<CreatePaymentResponse> create(@RequestBody @Valid CreatePaymentRequest request) {
        String paymentId = UUID.randomUUID().toString();
        return commandGateway.send(new CreatePaymentCommand(paymentId, request.customerId(), request.amount(), request.currency()))
                .thenApply(result -> new CreatePaymentResponse(paymentId, "/payments/v1/payments/" + paymentId));
    }
}
