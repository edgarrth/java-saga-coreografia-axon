# PoC Java 25 - Saga Coreografía con Axon Framework sin Axon Server

PoC de **payment processing** usando **Java 25**, **Spring Boot**, **Axon Framework sin Axon Server**, **PostgreSQL como Event Store/Read Model** y **Kafka como broker de publicación de eventos de dominio**.

> Axon Server está deshabilitado con `axon.axonserver.enabled=false`. Axon Framework usa JPA/PostgreSQL para persistir eventos, snapshots, tokens y el estado de procesamiento.

## Funcionalidad

La PoC modela un flujo de pago event-driven con coreografía:

```text
PaymentCreatedEvent
  -> FundsReservationPolicy
  -> ReserveFundsCommand
      -> OK: FundsReservedEvent
          -> PaymentFundsPolicy
          -> MarkFundsReservedCommand
          -> PaymentFundsReservedEvent
          -> FraudPolicy
              -> MarkFraudApprovedCommand -> FraudApprovedEvent -> SettlementPolicy -> PaymentSettledEvent
              -> MarkFraudRejectedCommand -> FraudRejectedEvent -> CompensationPolicy -> ReleaseFundsCommand -> FundsReleasedEvent -> CancelPaymentCommand -> PaymentCancelledEvent
      -> ERROR: FailPaymentCommand -> PaymentFailedEvent
```

Reglas de demo:

- `amount <= 1000`: pago aprobado y liquidado.
- `amount > 1000`: fraude rechazado, se liberan fondos y el pago se cancela.
- `amount > 5000`: falla la reserva de fondos por saldo insuficiente de demo y el pago termina en `FAILED`.

## Arquitectura

```mermaid
flowchart LR
    Client[REST Client] --> API[Spring REST Controller]
    API --> CG[Axon CommandGateway]
    CG --> PA[Payment Aggregate]
    CG --> FA[Funds Reservation Aggregate]

    PA --> ES[(PostgreSQL Event Store)]
    FA --> ES

    ES --> P1[FundsReservationPolicy]
    ES --> P2[PaymentFundsPolicy]
    ES --> P3[FraudPolicy]
    ES --> P4[SettlementPolicy]
    ES --> P5[CompensationPolicy]
    ES --> PR[Payment Projection]
    ES --> KP[Kafka Domain Event Publisher]

    PR --> RM[(payment_view Read Model)]
    KP --> K[(Kafka topic: payment-domain-events)]
    Client --> Q[Query REST Controller]
    Q --> QG[Axon QueryGateway]
    QG --> PR
```

## Estructura del proyecto

```text
axon-saga-choreography-poc/
├── pom.xml
├── README.md
├── infraestructura/
│   ├── docker-compose.yml
│   ├── docker/Dockerfile
│   ├── datasets/
│   │   ├── README.md
│   │   └── sql/001-init-reference-data.sql
│   ├── requests/
│   ├── responses/
│   └── scripts/
└── src/
    ├── test/                    # Tests de aggregates Axon
    └── main/
    ├── java/com/edgarrt/poc/payments/
    │   ├── application/
    │   │   ├── command/        # Commands Axon
    │   │   ├── policy/         # Coreografía y compensaciones
    │   │   ├── projection/     # Read model y QueryHandlers
    │   │   └── query/          # Queries Axon
    │   ├── domain/
    │   │   ├── aggregate/      # Aggregates DDD event-sourced
    │   │   ├── event/          # Domain Events
    │   │   └── model/          # Value objects / enums
    │   └── infrastructure/
    │       ├── messaging/      # Publicación de eventos a Kafka
    │       ├── persistence/    # JPA read model
    │       └── rest/           # REST API
    └── resources/application.yml
```

## Código principal

### Commands

Los commands expresan intención:

```java
CreatePaymentCommand
ReserveFundsCommand
MarkFundsReservedCommand
MarkFraudApprovedCommand
MarkFraudRejectedCommand
MarkPaymentSettledCommand
ReleaseFundsCommand
CancelPaymentCommand
FailPaymentCommand
```

### Events

Los eventos expresan hechos ocurridos:

```java
PaymentCreatedEvent
FundsReservedEvent
PaymentFundsReservedEvent
FraudApprovedEvent
FraudRejectedEvent
FundsReleasedEvent
PaymentSettledEvent
PaymentCancelledEvent
PaymentFailedEvent
```

### Aggregates

- `PaymentAggregate`: controla el estado principal del pago.
- `FundsReservationAggregate`: controla la reserva/liberación de fondos.

### Policies de coreografía

No hay una saga central tipo orquestador. Cada policy reacciona a eventos y emite nuevos commands:

- `FundsReservationPolicy`
- `PaymentFundsPolicy`
- `FraudPolicy`
- `SettlementPolicy`
- `CompensationPolicy`

### Queries

Las consultas no leen el Event Store directamente. Leen el read model `payment_view` usando:

```java
GetPaymentByIdQuery
FindPaymentsQuery
```

## Levantar infraestructura

Desde la raíz del proyecto:

```bash
./infraestructura/scripts/start-infra.sh
```

Equivalente manual:

```bash
docker compose -f infraestructura/docker-compose.yml up -d --wait
docker compose -f infraestructura/docker-compose.yml ps
```

> No ejecutes `mvn spring-boot:run` antes de que PostgreSQL esté `healthy`. Si PostgreSQL no está levantado, la aplicación fallará con `Connection to localhost:5432 refused`; el mensaje posterior de Hibernate sobre el dialecto es consecuencia de no poder consultar la metadata JDBC.

Si habías levantado una versión anterior de esta PoC con PostgreSQL 18 y quieres recrear completamente el volumen:

```bash
./infraestructura/scripts/reset-infra.sh
```

Servicios:

| Servicio | Puerto | Uso |
|---|---:|---|
| PostgreSQL | 5432 | Event Store + Read Model |
| Kafka | 9092 | Broker de eventos publicados |
| Kafka UI | 8085 | Visualización de topics |

Kafka usa dos listeners:

- `localhost:9092`: acceso desde la aplicación ejecutada en el host.
- `kafka:29092`: comunicación interna entre contenedores (`kafka-init` y `kafka-ui`).

Kafka UI:

```text
http://localhost:8085
```

## Ejecutar el proyecto

Tecnologias:

- Java 25
- Spring Boot 4.1.0
- Axon Framework 4.13.2
- PostgreSQL 18 Alpine
- Apache Kafka 4.1.2
- Jackson 3 para serialización Axon (`axon.serializer.*=jackson3`)

Comandos:

```bash
# Recomendado al pasar desde una revisión anterior de esta PoC:
./infraestructura/scripts/reset-infra.sh

mvn clean package
mvn spring-boot:run
```

### Compatibilidad Spring Boot 4 / Kafka

En Spring Boot 4 la auto-configuración de Kafka está modularizada. Para que Spring Boot cree
automáticamente `ProducerFactory`, `KafkaAdmin` y `KafkaTemplate`, esta PoC usa:

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-kafka</artifactId>
</dependency>
```

No reemplaces ese starter por la dependencia directa `org.springframework.kafka:spring-kafka`: esa
librería contiene las APIs de Spring Kafka, pero por sí sola no incorpora el módulo de
auto-configuración de Spring Boot 4 que crea el `KafkaTemplate` requerido por
`KafkaDomainEventPublisher`.

La serialización del producer usa `JacksonJsonSerializer`, que es la variante de Spring Kafka 4
para Jackson 3. La clase antigua `JsonSerializer` quedó deprecada en Spring Kafka 4 porque usa
el stack Jackson 2. El producer configura `acks=all` e idempotencia y desactiva type headers
porque el mensaje ya lleva un envelope JSON explícito (`paymentId`, `eventType`, `payload`).

Todos los eventos publicados implementan `PaymentDomainEvent`. `KafkaDomainEventPublisher` usa
`paymentId` como key de Kafka, de modo que los eventos de un mismo pago se mantienen en la misma
partición y conservan orden por pago; además, el handler no captura accidentalmente eventos que
no pertenecen a este dominio.

### Axon JPA Event Store: usar la auto-configuración del starter

Con `axon.axonserver.enabled=false` y JPA disponible, Axon 4.13 configura automáticamente el
`JpaEventStorageEngine` y registra en la persistence unit sus entidades internas, entre ellas
`DomainEventEntry` y `SnapshotEventEntry`.

Por ese motivo esta PoC **no declara manualmente un bean `EventStorageEngine`**. Hacerlo evita que
se aplique `JpaEventStoreAutoConfiguration`; en ese caso Hibernate puede arrancar sin registrar
`DomainEventEntry` y el primer command de creación termina con un error como:

```text
Unknown entity type 'org.axonframework.eventsourcing.eventstore.jpa.DomainEventEntry'
```

La prueba `AxonJpaEventStoreIntegrationTest` protege específicamente contra esa regresión: valida
que `DomainEventEntry` pertenece al metamodelo JPA, envía un `CreatePaymentCommand` real y luego
lee el `PaymentCreatedEvent` desde el `EventStore`.

### Compatibilidad Spring Boot 4 / Axon / Jackson

Spring Boot 4 usa Jackson 3 (`tools.jackson.*`). Por eso esta PoC configura explícitamente
Axon 4.13 con `jackson3` para los serializers `general`, `events` y `messages`. Usar el valor
`jackson` selecciona el serializer Jackson 2 de Axon y provoca un `ClassNotFoundException`
para `com.fasterxml.jackson.databind.ObjectMapper`.

Si ejecutaste una versión anterior de la PoC que alcanzó a persistir eventos con otro
serializer/formato, recrea la infraestructura antes de validar esta versión:

```bash
./infraestructura/scripts/reset-infra.sh
```

### Verificación end-to-end

Para ejecutar una validación reproducible completa (recrea los volúmenes de la PoC):

```bash
./infraestructura/scripts/verify.sh
```

El script ejecuta `mvn clean package`, espera a que la aplicación esté `UP` y valida además:

- creación de `domain_event_entry`, `snapshot_event_entry`, `token_entry` y `payment_view`;
- persistencia real de eventos Axon en `domain_event_entry`;
- los tres caminos de negocio (`SETTLED`, `CANCELLED` y `FAILED`);
- read model con exactamente los tres pagos de prueba después del reset;
- publicación de exactamente los 13 eventos esperados en `payment-domain-events`;
- `paymentId` como key de Kafka y distribución correcta de eventos por cada pago;
- distribución esperada de tipos de evento persistidos en `domain_event_entry`;
- ausencia en el log de las regresiones conocidas de `DomainEventEntry`, `KafkaTemplate` y Jackson 2.

La configuración puede sobrescribirse con variables de entorno:

```bash
DB_URL=jdbc:postgresql://localhost:5432/paymentsdb
DB_USERNAME=payments
DB_PASSWORD=payments
KAFKA_BOOTSTRAP_SERVERS=localhost:9092
KAFKA_DOMAIN_EVENTS_ENABLED=true
```

También puedes importar la carpeta directamente en IntelliJ IDEA como proyecto Maven.

## Requests

### Crear pago aprobado

```bash
curl -X POST http://localhost:8080/payments/v1/payments \
  -H "Content-Type: application/json" \
  -d '{
    "customerId": "cus-001",
    "amount": 250.00,
    "currency": "PEN"
  }'
```

### Crear pago rechazado con compensación

```bash
curl -X POST http://localhost:8080/payments/v1/payments \
  -H "Content-Type: application/json" \
  -d '{
    "customerId": "cus-001",
    "amount": 1500.00,
    "currency": "PEN"
  }'
```

### Crear pago con reserva fallida

```bash
curl -X POST http://localhost:8080/payments/v1/payments \
  -H "Content-Type: application/json" \
  -d '{
    "customerId": "cus-001",
    "amount": 5500.00,
    "currency": "PEN"
  }'
```

El estado final esperado en el read model es `FAILED`.

### Consultar pago

```bash
curl http://localhost:8080/payments/v1/payments/{paymentId}
```

El `POST` devuelve HTTP `202 Accepted` y los processors de Axon son `tracking`, por lo que el read model es eventualmente consistente. Un `GET` inmediatamente posterior puede responder temporalmente `404`; vuelve a consultar hasta que la proyección procese el evento.

### Listar pagos

```bash
curl http://localhost:8080/payments/v1/payments
```

## Ver eventos en base de datos

```bash
docker exec -it axon-payments-postgres psql -U payments -d paymentsdb
```

```sql
select aggregate_identifier, type, sequence_number, payload_type
from domain_event_entry
order by global_index;

select * from payment_view;
```

## Ver eventos publicados en Kafka

```bash
docker exec -it axon-payments-kafka \
  /opt/kafka/bin/kafka-console-consumer.sh \
  --bootstrap-server localhost:29092 \
  --topic payment-domain-events \
  --from-beginning
```

## Notas de diseño

- Es una PoC de coreografía, no de orquestación centralizada.
- Kafka se usa como broker externo para publicar eventos de dominio; Axon usa PostgreSQL como Event Store.
- Los eventos Kafka usan `paymentId` como key para preservar orden por pago entre particiones.
- Los eventos Kafka usan `paymentId` como key para preservar orden por pago entre particiones.
- Las compensaciones son acciones de negocio nuevas, no rollback técnico de base de datos.
- `payment_view` es un read model; la fuente de verdad son los eventos en `domain_event_entry`.
- El JPA Event Store se deja a la auto-configuración oficial de Axon; no se sobrescribe `EventStorageEngine`.
- `CompensationPolicy` está configurada como processor `tracking`, igual que el resto de policies de la coreografía.
- Los fallos del command de reserva se traducen a `FailPaymentCommand`, evitando pagos indefinidamente en `CREATED`.


