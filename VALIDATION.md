# Validación de la PoC

Esta revisión agrega protecciones específicas para los errores encontrados durante las pruebas de arranque y ejecución.

## Regresiones cubiertas

- PostgreSQL/Event Store: Axon registra `DomainEventEntry` mediante su auto-configuración JPA; no existe un `EventStorageEngine` manual que la desactive.
- Serialización Axon: `general`, `events` y `messages` usan `jackson3`.
- Kafka/Spring Boot 4: se usa `spring-boot-starter-kafka`, por lo que existe `KafkaTemplate`.
- Kafka/Jackson 3: el producer usa `JacksonJsonSerializer`.
- Publicación Kafka: solo se publican `PaymentDomainEvent` y la key es `paymentId`.
- Flujo funcional: los escenarios de demo terminan en `SETTLED`, `CANCELLED` y `FAILED`.

## Tests incluidos

- `PaymentAggregateTest`
- `FundsReservationAggregateTest`
- `ApplicationContextSmokeTest`
- `AxonJackson3SerializerTest`
- `AxonJpaEventStoreIntegrationTest`

`AxonJpaEventStoreIntegrationTest` valida explícitamente que `DomainEventEntry` pertenece al metamodelo JPA, persiste un evento real en el Event Store y ejecuta los tres caminos de la coreografía sobre H2.

## Verificación end-to-end reproducible

Ejecutar desde la raíz:

```bash
./infraestructura/scripts/verify.sh
```

El script recrea PostgreSQL/Kafka, ejecuta `mvn clean package`, arranca el JAR y comprueba:

1. health de la aplicación;
2. tablas JPA/Axon requeridas;
3. POST de los tres escenarios;
4. estados finales `SETTLED`, `CANCELLED`, `FAILED`;
5. exactamente 13 eventos persistidos y su distribución por tipo;
6. exactamente 3 filas en el read model;
7. exactamente 13 mensajes Kafka;
8. key Kafka igual a `paymentId` y tipos esperados por pago;
9. ausencia de las firmas de error ya encontradas (`DomainEventEntry`, `KafkaTemplate`, Jackson 2).

## Validación realizada al empaquetar esta revisión

En el entorno de generación se verificaron parseo de POM/YAML/JSON, sintaxis Bash, correspondencia exacta entre los siete `@ProcessingGroup` y la configuración, ausencia de Event Store JPA manual, contrato de los nueve eventos de dominio y compilación estática de `src/main` + `src/test`.

El entorno de generación no dispone de Docker/Maven/JDK 25 ejecutables, por lo que la prueba end-to-end real debe ejecutarse con `verify.sh` en un host que disponga de esas herramientas. El script está diseñado para fallar ante cualquier diferencia respecto de los resultados esperados, no solo ante fallos de arranque.
