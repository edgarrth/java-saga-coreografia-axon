# Datasets de la PoC

Esta carpeta contiene scripts para preparar datos de referencia en PostgreSQL.

## Qué contiene

```text
infraestructura/datasets/sql/001-init-reference-data.sql
```

Crea la tabla `demo_customer_balance` e inserta clientes de prueba:

| customer_id | balance | currency |
|---|---:|---|
| cus-001 | 5000.00 | PEN |
| cus-002 | 700.00 | PEN |
| cus-003 | 12000.00 | USD |

## Cómo se ejecuta

Al levantar Docker Compose, PostgreSQL ejecuta automáticamente los scripts montados en:

```text
/docker-entrypoint-initdb.d
```

Comando:

```bash
docker compose -f infraestructura/docker-compose.yml up -d --wait
```

## Nota

Los eventos de Axon (`domain_event_entry`, `snapshot_event_entry`, `token_entry`, etc.) y el read model `payment_view` se crean automáticamente al iniciar la aplicación por `spring.jpa.hibernate.ddl-auto=update`.

## Alcance del dataset

La tabla es únicamente **referencial** para la PoC. El `FundsReservationAggregate` no consulta
esta tabla: para mantener el ejemplo centrado en event sourcing/coreografía, simula saldo
insuficiente con la regla determinística `amount > 5000`. En una implementación real, la
disponibilidad de fondos provendría del bounded context/servicio responsable de cuentas o saldo,
no del read model de pagos.
