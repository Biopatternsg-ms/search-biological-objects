# Phase 0 Research: Durable Queue-Based Processing for PubTator Biological Objects

**Feature**: `010-pubtator-rabbitmq-queue-processing`  
**Date**: 2026-12-24

## 1. Messaging Extension & Broker Configuration

- **Decision**: Add `io.quarkus:quarkus-messaging-rabbitmq` (managed by `quarkus-bom` `3.31.4`) and configure SmallRye Reactive Messaging outgoing (`pubtator-objects-out`) and incoming (`pubtator-objects-in`) channels in `src/main/resources/application.properties` using environment variables `RABBIT_HOST` (default `localhost`), `RABBIT_PORT` (default `5672`), `RABBIT_USER`, and `RABBIT_PASSWORD`.
- **Rationale**: Aligns directly with the BioPatternsG microservice ecosystem (`services/ontologies`, `services/pubmed-integration`) and provides durable exchanges (`exchange-pubtator-objects`, `durable=true`) and durable queues (`pubtator-objects-queue`, `durable=true`) so queued PubTator entities survive service restarts.
- **Alternatives considered**:
  - Keeping in-memory `CompletableFuture` (`AsyncPubtatorObjectsDispatcher`): Rejected because pending items are lost on restart and concurrent HTTP batches overload MongoDB and external APIs.
  - Database-backed polling outbox table: Rejected because RabbitMQ is already standardized across the BioPatternsG ecosystem and natively provides push-based sequential backpressure.

## 2. Strictly Sequential Single-Object Consumption

- **Decision**: Configure `mp.messaging.incoming.pubtator-objects-in.max-inflight-messages=1` and annotate the consumer method in `PubtatorObjectQueueConsumer` with `@Incoming("pubtator-objects-in")`, `@Blocking` (default `ordered = true`), and `@ActivateRequestContext`.
- **Rationale**: `max-inflight-messages=1` restricts RabbitMQ prefetch/in-flight delivery to a single unacknowledged message, and `@Blocking` with ordered execution runs processing on a worker thread strictly one message at a time. `@ActivateRequestContext` ensures CDI request-scoped beans (if any downstream Panache or REST client internals require an active request context) operate cleanly outside an HTTP request.
- **Alternatives considered**:
  - Concurrent consumer worker pool (`@Blocking(ordered = false)` or `max-inflight-messages > 1`): Explicitly rejected to protect MongoDB case-insensitive regex synonym queries and external biological API rate limits (HGNC, UniProt, SRI Node Normalization, SRI Name Resolution).
  - Reactive non-blocking consumer without `@Blocking`: Rejected because `BiologicalObjectRepository` (MongoDB Panache blocking) and MicroProfile REST clients are synchronous blocking calls that must not run on the Vert.x event loop.

## 3. Synchronous Publish Error Detection & Partial Batch Accounting

- **Decision**: In `RabbitMqPubtatorQueueAdapter`, publish each `PubtatorObjectMessage` via `@Channel("pubtator-objects-out") Emitter<PubtatorObjectMessage>` and await completion (e.g., `emitter.send(message).toCompletableFuture().join()`) so broker errors propagate cleanly to the caller/adapter boundary, or return/throw cleanly so `EnqueuePubtatorBiologicalObjectsUseCase` can catch per-item publish failures, log them, continue attempting remaining valid items, and return only the count of successfully enqueued items (`totalObjects`).
- **Rationale**: Directly implements Clarification Session 2026-12-24 (Option A): `Emitter.send(payload)` returns a `CompletionStage<Void>`; awaiting completion ensures publishing errors (such as a down broker or channel NACK) are detected immediately rather than silently dropped, allowing accurate `totalObjects` reporting and structured summary logs (`enqueued`, `skipped`, `failed`).
- **Alternatives considered**:
  - Fire-and-forget `emitter.send(message)` without awaiting completion: Rejected because publishing failures would go unobserved during the HTTP call and `totalObjects` would over-report enqueued items.
  - Aborting the entire batch with HTTP 503 on first failure: Rejected per Clarification Session 2026-12-24 in favor of non-blocking partial acceptance with accurate `totalObjects`.

## 4. Consumer Fault Isolation & Deserialization Safety

- **Decision**: Configure `mp.messaging.incoming.pubtator-objects-in.failure-strategy=reject` AND wrap message deserialization (`JsonObject.mapTo(PubtatorObjectMessage.class)`) and inbound port invocation (`processPubtatorBiologicalObject.execute(...)`) inside a `try/catch (Exception e)` block in `PubtatorObjectQueueConsumer` that logs the error and returns cleanly (preventing infinite redelivery).
- **Rationale**: Accepting `io.vertx.core.json.JsonObject` on the `@Incoming` method and converting inside `try/catch` handles malformed JSON shapes gracefully without crashing the consumer loop, while `failure-strategy=reject` acts as a second safety net at the connector level for unparseable frames or unexpected connector errors.
- **Alternatives considered**:
  - `failure-strategy=nack` with requeue: Rejected because a malformed or failing message would loop infinitely and deadlock the single-concurrency queue.
  - Custom Dead Letter Queue (DLQ) replay service: Explicitly out of scope for this iteration.

## 5. Hexagonal Architecture & ArchUnit Compliance

- **Decision**:
  - Domain Inbound Ports:
    - `com.biopatternsg.domain.port.in.EnqueuePubtatorBiologicalObjects` (`int execute(List<PubtatorBiologicalObject> pubtatorObjects)`)
    - `com.biopatternsg.domain.port.in.ProcessPubtatorBiologicalObject` (`void execute(PubtatorBiologicalObject pubtatorObject)`)
  - Domain Outbound Port:
    - `com.biopatternsg.domain.port.out.messaging.PubtatorObjectQueuePublisher` (`void publish(PubtatorBiologicalObject pubtatorObject)`)
  - Application Use Cases:
    - `com.biopatternsg.application.usecase.EnqueuePubtatorBiologicalObjectsUseCase`
    - `com.biopatternsg.application.usecase.ProcessPubtatorBiologicalObjectUseCase`
  - Application Service:
    - Refactor `PubtatorBiologicalObjectService` / `PubtatorBiologicalObjectServiceImpl` from `upsertAll(List<...>)` to `upsert(PubtatorBiologicalObject pubtatorObject)`.
  - Infrastructure Adapters & Mappers:
    - Outbound Adapter: `com.biopatternsg.infrastructure.adapters.out.messaging.RabbitMqPubtatorQueueAdapter` (ends with `Adapter` per `ArchitectureLayerTest.adaptersNamingConventionTest`).
    - Inbound Consumer: `com.biopatternsg.infrastructure.adapters.in.messaging.PubtatorObjectQueueConsumer` (resides outside `restcontrollers` per `ArchitectureLayerTest.controllersNamingConventionTest`, invokes only `ProcessPubtatorBiologicalObject` inbound port).
    - Message DTO: `com.biopatternsg.infrastructure.adapters.dtos.PubtatorObjectMessage` (Java `record` — satisfies explicit `toString()` rule).
    - Static Mapper: `com.biopatternsg.infrastructure.adapters.mappers.PubtatorMessageMapper` (`public final`, private constructor, stateless `public static` methods, zero CDI annotations — satisfies `ArchitectureLayerTest.staticMappersShouldBeStatelessFinalUtilityClassesTest`).
  - Cleanup: Remove `AsyncPubtatorObjectsDispatcher`, `UpsertPubtatorBiologicalObjects`, `UpsertPubtatorBiologicalObjectsUseCase`, and `.agents/use_cases/UpsertPubtatorBiologicalObjectsUseCase.md` (and update tests + docs).
- **Rationale**: Satisfies every rule in `ArchitectureLayerTest` and `DocumentationGovernanceTest` while keeping `domain.*` 100% free of SmallRye/RabbitMQ/Quarkus imports.
- **Alternatives considered**:
  - Placing `PubtatorObjectQueueConsumer` in `restcontrollers`: Rejected because `controllersNamingConventionTest` enforces `*Controller` suffix there.
  - Injecting `PubtatorBiologicalObjectService` directly into `PubtatorObjectQueueConsumer`: Rejected because `ArchitectureLayerTest.layerApplicationTest` forbids infrastructure from accessing `application..` directly.

## 6. Test Profile Isolation (No Live RabbitMQ Required)

- **Decision**: Keep unit tests pure JUnit 5 + Mockito (matching all existing tests in `src/test/java`) and add `%test.quarkus.rabbitmq.devservices.enabled=false` in `src/main/resources/application.properties`.
- **Rationale**: Guarantees `./mvnw test` runs fast and deterministically in CI/local environments without Docker or an external RabbitMQ instance.
- **Alternatives considered**:
  - Testcontainers / RabbitMQ DevServices in unit tests: Rejected because requirement explicitly mandates `./mvnw test` must run cleanly without a live RabbitMQ broker.
