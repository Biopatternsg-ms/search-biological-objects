# Phase 0 Research: Consumer-Only PubTator Biological Object Queue Processing

**Feature**: `011-consume-only-pubtator-queue`  
**Date**: 2026-12-24

## 1. Scope of Producer & HTTP Endpoint Removal

- **Decision**: Remove the entire HTTP enqueue entry point and RabbitMQ producer side from `search-biological-objects`:
  - `BiologicalObjectController`: remove `POST /biological-object/pubtator` (`upsertPubtatorObjects`), `EnqueuePubtatorBiologicalObjects` field, and unused imports.
  - Domain & Application: delete `EnqueuePubtatorBiologicalObjects` (inbound port), `EnqueuePubtatorBiologicalObjectsUseCase`, and `PubtatorObjectQueuePublisher` (outbound port, plus empty `domain.port.out.messaging` package).
  - Infrastructure: delete `RabbitMqPubtatorQueueAdapter` (plus empty `infrastructure.adapters.out.messaging` package), `PubtatorBiologicalObjectRequest`, and `PubtatorObjectsAcceptedResponse`.
  - Mappers: remove `pubtatorRequestToModel` and `pubtatorRequestListToModels` from `BiologicalObjectDtoMapper`; remove unused `toMessage` from `PubtatorMessageMapper` (retaining `toDomain`).
  - Configuration: remove `mp.messaging.outgoing.pubtator-objects-out.*` from `src/main/resources/application.properties`.
- **Rationale**: Upstream `pubmed-integration` (`REQ-PUBMED-FEAT-02`) now publishes directly to `exchange-pubtator-objects` with routing key `pubtator-objects-queue`. Keeping a duplicate HTTP enqueue endpoint and producer channel in `search-biological-objects` introduces redundant surface area and dead configuration.
- **Alternatives considered**:
  - Keeping `POST /biological-object/pubtator` as deprecated: Rejected because the requirement explicitly mandates removing the HTTP endpoint and outgoing channel to make `search-biological-objects` strictly consumer-only.

## 2. Preserving Consumer Messaging Contract Intact

- **Decision**: Keep `PubtatorObjectQueueConsumer`, `PubtatorObjectMessage`, `PubtatorMessageMapper.toDomain(...)`, `PubtatorBiologicalObject`, `ProcessPubtatorBiologicalObject`, `ProcessPubtatorBiologicalObjectUseCase`, `PubtatorBiologicalObjectService`, `PubtatorBiologicalObjectServiceImpl`, `mp.messaging.incoming.pubtator-objects-in.*`, `rabbitmq-*`, and `%test.quarkus.rabbitmq.devservices.enabled=false` intact.
- **Rationale**: Ensures 100% compatibility with `pubmed-integration`'s outgoing RabbitMQ contract (`exchange-pubtator-objects` → `pubtator-objects-queue`, `max-inflight-messages=1`, `failure-strategy=reject`) and zero regressions in sequential biological object resolution, duplicate prevention, and ontology tree construction.
- **Alternatives considered**:
  - Changing queue or exchange names: Rejected because the broker topology is shared with `pubmed-integration`.

## 3. Defensive Consumer Validation for External Producers

- **Decision**: Add an explicit guard in `PubtatorObjectQueueConsumer#consume(JsonObject payload)` checking `message == null || message.name() == null || message.name().isBlank()` after `payload.mapTo(PubtatorObjectMessage.class)`, logging a warning and returning immediately before invoking `ProcessPubtatorBiologicalObject.execute(...)`.
- **Rationale**: With publishing delegated to an external microservice (`pubmed-integration`), the consumer cannot rely on an internal producer to filter blank or missing names. Guarding at the consumer boundary (in addition to the existing null-payload guard, `try/catch`, and `ProcessPubtatorBiologicalObjectUseCase` guard) prevents invalid external payloads from reaching domain/application layers or crashing the sequential loop.
- **Alternatives considered**:
  - Relying solely on `ProcessPubtatorBiologicalObjectUseCase` validation: Rejected because explicit consumer-boundary validation is mandated by `REQ-BIOOBJ-REFACTOR-11` Section 3.3 and provides clearer queue-level diagnostic warnings.

## 4. Test Suite, Governance & Gateway Alignment

- **Decision**:
  - Delete obsolete tests: `EnqueuePubtatorBiologicalObjectsUseCaseTest`, `RabbitMqPubtatorQueueAdapterTest`.
  - Update `BiologicalObjectControllerTest` (remove `POST /biological-object/pubtator` tests and `EnqueuePubtatorBiologicalObjects` mock), `BiologicalObjectDtoMapperTest` (remove `pubtatorRequestListToModels` test), and `PubtatorMessageMapperTest` (update to test `toDomain` only).
  - Add a test case in `PubtatorObjectQueueConsumerTest` verifying that a JSON payload with a null or blank `name` logs a warning and skips without invoking `ProcessPubtatorBiologicalObject`.
  - Delete `.agents/use_cases/EnqueuePubtatorBiologicalObjectsUseCase.md` and update `.agents/use_cases/README.md`, `.agents/architecture.md`, and `README.md` to reflect consumer-only RabbitMQ processing.
  - Verify `services/krakend-gateway/krakend.json` contains no dangling route targeting `/biological-object/pubtator`.
- **Rationale**: Required to pass `ArchitectureLayerTest`, `DocumentationGovernanceTest` (no orphan Use Case docs), and full `./mvnw test` without a live RabbitMQ broker.
- **Alternatives considered**: None.
