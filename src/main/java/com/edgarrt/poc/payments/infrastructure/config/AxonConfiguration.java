package com.edgarrt.poc.payments.infrastructure.config;

import org.axonframework.common.transaction.TransactionManager;
import org.axonframework.eventsourcing.eventstore.EventStorageEngine;
import org.axonframework.eventsourcing.eventstore.jpa.JpaEventStorageEngine;
import org.axonframework.serialization.Serializer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

@Configuration
public class AxonConfiguration {

    @PersistenceContext
    private EntityManager entityManager;

    @Bean
    public org.axonframework.common.jpa.EntityManagerProvider entityManagerProvider() {
        return () -> entityManager;
    }

    @Bean
    public EventStorageEngine eventStorageEngine(
            Serializer serializer,
            org.axonframework.common.jpa.EntityManagerProvider entityManagerProvider,
            TransactionManager transactionManager
    ) {
        return JpaEventStorageEngine.builder()
                .snapshotSerializer(serializer)
                .eventSerializer(serializer)
                .entityManagerProvider(entityManagerProvider)
                .transactionManager(transactionManager)
                .build();
    }
}
