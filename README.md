# PoC Java 25 - Saga Coreografía con Axon Framework sin Axon Server

PoC de **payment processing** usando **Java 25**, **Spring Boot**, **Axon Framework sin Axon Server**, **PostgreSQL como Event Store/Read Model** y **Kafka como broker de publicación de eventos de dominio**.

> Axon Server está deshabilitado con `axon.axonserver.enabled=false`. Axon Framework usa JPA/PostgreSQL para persistir eventos, snapshots, tokens y el estado de procesamiento.

## Funcionalidad

La PoC modela un flujo de pago distribuido con coreografía:

```text
PaymentCreatedEvent
  -> FundsReservationPolicy
  -> ReserveFundsCommand
  -> FundsReservedEvent
  -> PaymentFundsPolicy
  -> MarkFundsReservedCommand
  -> PaymentFundsReservedEvent
  -> FraudPolicy
      -> MarkFraudApprovedCommand -> FraudApprovedEvent -> SettlementPolicy -> PaymentSettledEvent
      -> MarkFraudRejectedCommand -> FraudRejectedEvent -> CompensationPolicy -> ReleaseFundsCommand -> FundsReleasedEvent -> CancelPaymentCommand -> PaymentCancelledEvent
```

Reglas de demo:

- `amount <= 1000`: pago aprobado y liquidado.
- `amount > 1000`: fraude rechazado, se liberan fondos y el pago se cancela.
- `amount > 5000`: falla la reserva de fondos por saldo insuficiente de demo.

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
│   └── responses/
└── src/main/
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
    │       ├── config/         # Axon sin server + JPA Event Store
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
MarkFraudApprovedCommand
MarkFraudRejectedCommand
ReleaseFundsCommand
CancelPaymentCommand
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
docker compose -f infraestructura/docker-compose.yml up -d
```

Servicios:

| Servicio | Puerto | Uso |
|---|---:|---|
| PostgreSQL | 5432 | Event Store + Read Model |
| Kafka | 9092 | Broker de eventos publicados |
| Kafka UI | 8085 | Visualización de topics |

Kafka UI:

```text
http://localhost:8085
```

## Ejecutar el proyecto

Requisitos:

- Java 25
- Maven 3.9+
- Docker / Docker Compose

Comandos:

```bash
mvn clean package
mvn spring-boot:run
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

### Consultar pago

```bash
curl http://localhost:8080/payments/v1/payments/{paymentId}
```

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
  --bootstrap-server localhost:9092 \
  --topic payment-domain-events \
  --from-beginning
```

## Notas de diseño

- Es una PoC de coreografía, no de orquestación centralizada.
- Kafka se usa como broker externo para publicar eventos de dominio; Axon usa PostgreSQL como Event Store.
- Las compensaciones son acciones de negocio nuevas, no rollback técnico de base de datos.
- `payment_view` es un read model; la fuente de verdad son los eventos en `domain_event_entry`.

## Versiones usadas

- Java 25
- Spring Boot 4.1.0
- Axon Framework 4.13.1
- PostgreSQL 18 Alpine
- Apache Kafka 4.1.1
