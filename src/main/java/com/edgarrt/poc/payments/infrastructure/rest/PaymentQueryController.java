package com.edgarrt.poc.payments.infrastructure.rest;

import com.edgarrt.poc.payments.application.query.FindPaymentsQuery;
import com.edgarrt.poc.payments.application.query.GetPaymentByIdQuery;
import com.edgarrt.poc.payments.infrastructure.persistence.entity.PaymentView;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.concurrent.CompletableFuture;

@RestController
@RequestMapping("/payments/v1/payments")
public class PaymentQueryController {
    private final QueryGateway queryGateway;

    public PaymentQueryController(QueryGateway queryGateway) { this.queryGateway = queryGateway; }

    @GetMapping("/{paymentId}")
    public CompletableFuture<PaymentView> get(@PathVariable String paymentId) {
        return queryGateway.query(new GetPaymentByIdQuery(paymentId), PaymentView.class);
    }

    @GetMapping
    public CompletableFuture<List<PaymentView>> findAll() {
        return queryGateway.query(new FindPaymentsQuery(), ResponseTypes.multipleInstancesOf(PaymentView.class));
    }
}
