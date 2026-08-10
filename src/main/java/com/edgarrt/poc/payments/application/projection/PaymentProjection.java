package com.edgarrt.poc.payments.application.projection;

import com.edgarrt.poc.payments.application.query.FindPaymentsQuery;
import com.edgarrt.poc.payments.application.query.GetPaymentByIdQuery;
import com.edgarrt.poc.payments.domain.event.*;
import com.edgarrt.poc.payments.infrastructure.persistence.entity.PaymentView;
import com.edgarrt.poc.payments.infrastructure.persistence.repository.PaymentViewRepository;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.axonframework.queryhandling.QueryHandler;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@ProcessingGroup("payment-projection")
public class PaymentProjection {
    private final PaymentViewRepository repository;

    public PaymentProjection(PaymentViewRepository repository) { this.repository = repository; }

    @EventHandler
    public void on(PaymentCreatedEvent event) {
        repository.save(new PaymentView(event.paymentId(), event.customerId(), event.amount(), event.currency()));
    }

    @EventHandler
    public void on(PaymentFundsReservedEvent event) { repository.findById(event.paymentId()).ifPresent(v -> { v.markFundsReserved(event.reservationId()); repository.save(v); }); }
    @EventHandler
    public void on(FundsReleasedEvent event) { repository.findById(event.paymentId()).ifPresent(v -> { v.markFundsReleased(event.reason()); repository.save(v); }); }
    @EventHandler
    public void on(FraudApprovedEvent event) { repository.findById(event.paymentId()).ifPresent(v -> { v.markFraudApproved(); repository.save(v); }); }
    @EventHandler
    public void on(FraudRejectedEvent event) { repository.findById(event.paymentId()).ifPresent(v -> { v.markFraudRejected(event.reason()); repository.save(v); }); }
    @EventHandler
    public void on(PaymentSettledEvent event) { repository.findById(event.paymentId()).ifPresent(v -> { v.markSettled(event.settlementId()); repository.save(v); }); }
    @EventHandler
    public void on(PaymentCancelledEvent event) { repository.findById(event.paymentId()).ifPresent(v -> { v.markCancelled(event.reason()); repository.save(v); }); }
    @EventHandler
    public void on(PaymentFailedEvent event) { repository.findById(event.paymentId()).ifPresent(v -> { v.markFailed(event.reason()); repository.save(v); }); }

    @QueryHandler
    public List<PaymentView> handle(GetPaymentByIdQuery query) {
        return repository.findById(query.paymentId()).map(List::of).orElseGet(List::of);
    }

    @QueryHandler
    public List<PaymentView> handle(FindPaymentsQuery query) { return repository.findAll(); }
}
