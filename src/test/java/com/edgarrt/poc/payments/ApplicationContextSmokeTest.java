package com.edgarrt.poc.payments;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.beans.factory.annotation.Autowired;

import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {
                "spring.datasource.url=jdbc:h2:mem:payments;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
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
class ApplicationContextSmokeTest {

    @Autowired
    private KafkaTemplate<String, Object> kafkaTemplate;

    @Test
    void applicationContextStartsWithAxonJackson3AndKafkaTemplate() {
        // Context startup verifies Axon/JPA auto-configuration. This explicit
        // assertion prevents regressions where spring-kafka is on the classpath
        // but Spring Boot's Kafka auto-configuration module/starter is missing.
        assertNotNull(kafkaTemplate);
    }
}
