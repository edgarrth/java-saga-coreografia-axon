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

> No ejecutar `mvn spring-boot:run` antes de que PostgreSQL esté `healthy`. Si PostgreSQL no está levantado, la aplicación fallará con `Connection to localhost:5432 refused`; el mensaje posterior de Hibernate sobre el dialecto es consecuencia de no poder consultar la metadata JDBC.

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

### Axon JPA Event Store: usar la auto-configuración del starter

Con `axon.axonserver.enabled=false` y JPA disponible, Axon 4.13 configura automáticamente el
`JpaEventStorageEngine` y registra en la persistence unit sus entidades internas, entre ellas
`DomainEventEntry` y `SnapshotEventEntry`.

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
- `payment_view` es un read model; la fuente de verdad son los eventos en `domain_event_entry`.
- El JPA Event Store se deja a la auto-configuración oficial de Axon; no se sobrescribe `EventStorageEngine`.
- `CompensationPolicy` está configurada como processor `tracking`, igual que el resto de policies de la coreografía.
- Los fallos del command de reserva se traducen a `FailPaymentCommand`, evitando pagos indefinidamente en `CREATED`.


