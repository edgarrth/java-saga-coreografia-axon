package com.edgarrt.poc.payments;

import com.edgarrt.poc.payments.application.command.CreatePaymentCommand;
import com.edgarrt.poc.payments.domain.event.PaymentCreatedEvent;
import com.edgarrt.poc.payments.domain.model.PaymentStatus;
import com.edgarrt.poc.payments.infrastructure.persistence.repository.PaymentViewRepository;
import jakarta.persistence.EntityManagerFactory;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.eventsourcing.eventstore.EventStore;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {
                "spring.datasource.url=jdbc:h2:mem:axon-event-store;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
                "spring.datasource.driver-class-name=org.h2.Driver",
                "spring.datasource.username=sa",
                "spring.datasource.password=",
                "spring.jpa.hibernate.ddl-auto=create-drop",
                "spring.kafka.bootstrap-servers=localhost:19092",
                "app.kafka.domain-events.enabled=false",
                "axon.serializer.general=jackson3",
                "axon.serializer.events=jackson3",
                "axon.serializer.messages=jackson3"
        }
)
class AxonJpaEventStoreIntegrationTest {

    @Autowired
    private CommandGateway commandGateway;

    @Autowired
    private EventStore eventStore;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Autowired
    private PaymentViewRepository paymentViewRepository;

    @Test
    void axonJpaEventStoreRegistersDomainEventEntryAndPersistsAggregateEvent() {
        boolean domainEventEntryRegistered = entityManagerFactory.getMetamodel().getEntities().stream()
                .anyMatch(entityType -> entityType.getJavaType().getName()
                        .equals("org.axonframework.eventsourcing.eventstore.jpa.DomainEventEntry"));

        assertTrue(domainEventEntryRegistered,
                "Axon DomainEventEntry must belong to the JPA persistence unit");

        String paymentId = UUID.randomUUID().toString();
        commandGateway.sendAndWait(new CreatePaymentCommand(
                paymentId, "cus-integration", new BigDecimal("250.00"), "PEN"));

        var firstEvent = eventStore.readEvents(paymentId).asStream().findFirst().orElseThrow();

        assertEquals(0L, firstEvent.getSequenceNumber());
        assertTrue(firstEvent.getPayload() instanceof PaymentCreatedEvent);
        assertEquals(paymentId, ((PaymentCreatedEvent) firstEvent.getPayload()).paymentId());
    }
    @Test
    void choreographyCompletesApprovedRejectedAndFailedScenarios() throws InterruptedException {
        String approvedId = createPayment("250.00");
        String rejectedId = createPayment("1500.00");
        String failedId = createPayment("5500.00");

        awaitStatus(approvedId, PaymentStatus.SETTLED);
        awaitStatus(rejectedId, PaymentStatus.CANCELLED);
        awaitStatus(failedId, PaymentStatus.FAILED);
    }

    private String createPayment(String amount) {
        String paymentId = UUID.randomUUID().toString();
        commandGateway.sendAndWait(new CreatePaymentCommand(
                paymentId, "cus-integration", new BigDecimal(amount), "PEN"));
        return paymentId;
    }

    private void awaitStatus(String paymentId, PaymentStatus expected) throws InterruptedException {
        for (int attempt = 0; attempt < 100; attempt++) {
            var payment = paymentViewRepository.findById(paymentId);
            if (payment.isPresent() && payment.get().getStatus() == expected) {
                return;
            }
            Thread.sleep(100);
        }

        var last = paymentViewRepository.findById(paymentId)
                .map(view -> view.getStatus().name())
                .orElse("NOT_PROJECTED");
        fail("Payment " + paymentId + " did not reach " + expected + ". Last status: " + last);
    }

}
