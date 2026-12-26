# Implementation Plan: Durable Queue-Based Processing for PubTator Biological Objects

**Branch**: `010-pubtator-rabbitmq-queue-processing` | **Date**: 2026-12-24 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/010-pubtator-rabbitmq-queue-processing/spec.md`

## Summary

Replace the volatile in-memory asynchronous batch dispatch (`AsyncPubtatorObjectsDispatcher` + `UpsertPubtatorBiologicalObjectsUseCase`) behind `POST /biological-object/pubtator` with a durable RabbitMQ queue workflow (`quarkus-messaging-rabbitmq`). The HTTP endpoint preserves its exact `202 Accepted` contract while enqueuing each valid `PubtatorBiologicalObject` as an individual durable JSON message (`EnqueuePubtatorBiologicalObjectsUseCase` → `PubtatorObjectQueuePublisher` → `RabbitMqPubtatorQueueAdapter`). A strictly single-concurrency consumer (`PubtatorObjectQueueConsumer` with `max-inflight-messages=1`, `@Blocking`, `@ActivateRequestContext`, `failure-strategy=reject`) dequeues and resolves one object at a time through `ProcessPubtatorBiologicalObjectUseCase` → `PubtatorBiologicalObjectService.upsert(...)`, preserving all existing deduplication, duplicate-prevention, and fault-tolerant ontology-building rules.

## Technical Context

**Language/Version**: Java 21  
**Primary Dependencies**: Quarkus `3.31.4` (`quarkus-bom`), `quarkus-messaging-rabbitmq` (SmallRye Reactive Messaging), `quarkus-rest-jackson`, `quarkus-mongodb-panache`, `quarkus-rest-client-jackson`, Lombok `1.18.36`  
**Storage**: MongoDB (`BiologicalObjectCollection`, `MinedObjectCollection`) + RabbitMQ durable exchange (`exchange-pubtator-objects`) and durable queue (`pubtator-objects-queue`)  
**Testing**: JUnit 5, Mockito (`quarkus-junit5-mockito`), ArchUnit `1.4.1` (`ArchitectureLayerTest`, `DocumentationGovernanceTest`) — zero live RabbitMQ dependency during `./mvnw test`  
**Target Platform**: Linux server (JVM microservice in BioPatternsG ecosystem)  
**Project Type**: Backend microservice (Hexagonal Architecture)  
**Performance Goals**: Immediate non-blocking HTTP `202 Accepted` response on batch submission (0 synchronous catalog/external calls); strictly sequential 1-at-a-time consumer execution (`max-inflight-messages=1`) to protect MongoDB and external biological APIs  
**Constraints**: Maximum 3 parameters per method; strict hexagonal layer isolation; stateless `public final` static mappers; explicit `toString()` on all models/DTOs; English-only Use Case documentation with Mermaid sequence diagrams; backward-compatible `POST /biological-object/pubtator` contract  
**Scale/Scope**: Single microservice (`search-biological-objects`); replaces 1 legacy batch ingestion path with 2 focused Use Cases (enqueue + process single object) and removes superseded in-memory dispatcher artifacts

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principle | Status | Verification |
|-----------|--------|--------------|
| **I. Hexagonal Layer Isolation** | PASS | `domain.port.in.*` (`EnqueuePubtatorBiologicalObjects`, `ProcessPubtatorBiologicalObject`) and `domain.port.out.messaging.PubtatorObjectQueuePublisher` contain zero SmallRye/RabbitMQ/Quarkus imports. `application.*` depends only on `domain.*`. `BiologicalObjectController` and `PubtatorObjectQueueConsumer` invoke only `domain.port.in.*`. |
| **II. Use Cases & Application Services Encapsulation** | PASS | Enqueue logic lives in `EnqueuePubtatorBiologicalObjectsUseCase`; single-object orchestration lives in `ProcessPubtatorBiologicalObjectUseCase` delegating to `PubtatorBiologicalObjectService` interface (never `impl`). |
| **III. Zero Business Logic in Delivery & Outbound Adapters** | PASS | `BiologicalObjectController` only maps DTOs, invokes `EnqueuePubtatorBiologicalObjects`, and builds `Response.accepted(...)`. `PubtatorObjectQueueConsumer` only deserializes/maps and invokes `ProcessPubtatorBiologicalObject` with defensive error catching. `RabbitMqPubtatorQueueAdapter` only maps and emits to RabbitMQ. |
| **IV. Java 21 Clean Code & Method Discipline** | PASS | All new/modified methods accept ≤ 3 parameters; constructor injection (`private final` + `@RequiredArgsConstructor` or explicit `@Inject` for `@Channel Emitter`); `PubtatorObjectMessage` is a Java `record` (explicit `toString()`); empty collections returned instead of `null`. |
| **V. Stateless Pure Mappers & Naming Conventions** | PASS | `PubtatorMessageMapper` is `public final` with private constructor and `public static` null-safe methods (no CDI annotations). Naming matches ArchUnit rules: `*UseCase`, `*Controller`, `*Adapter` (`RabbitMqPubtatorQueueAdapter`); `PubtatorObjectQueueConsumer` sits in `infrastructure.adapters.in.messaging` (outside `restcontrollers`). |
| **Governance & Quality Gates** | PASS | Updates `.agents/use_cases/` (adds 2 English docs with Mermaid `sequenceDiagram`, removes `UpsertPubtatorBiologicalObjectsUseCase.md`), `.agents/use_cases/README.md`, `.agents/architecture.md`, `.specify/memory/constitution.md`, and `README.md`. Verified with `./mvnw clean compile` and `./mvnw test -Dtest=ArchitectureLayerTest,DocumentationGovernanceTest`. |

**Post-Phase 1 Re-Check**: PASS — all data models, contracts, and package placements satisfy every constitutional rule with zero exceptions.

## Project Structure

### Documentation (this feature)

```text
specs/010-pubtator-rabbitmq-queue-processing/
├── plan.md                                 # This file (/speckit-plan output)
├── research.md                             # Phase 0 research decisions
├── data-model.md                           # Phase 1 entities, message DTO, state transitions
├── quickstart.md                           # Phase 1 validation & runtime verification guide
├── contracts/
│   └── pubtator-queue-contract.md          # Phase 1 HTTP, RabbitMQ, and hexagonal port contracts
└── checklists/
    └── requirements.md                     # Spec quality validation checklist
```

### Source Code (repository root)

```text
pom.xml                                                                  # Add io.quarkus:quarkus-messaging-rabbitmq
README.md                                                                # Add RabbitMQ prerequisite & env vars
src/main/resources/application.properties                                # RabbitMQ connection, pubtator-objects-out/in channels, %test devservices off

src/main/java/com/biopatternsg/
├── domain/
│   └── port/
│       ├── in/
│       │   ├── EnqueuePubtatorBiologicalObjects.java                    # NEW inbound port
│       │   ├── ProcessPubtatorBiologicalObject.java                     # NEW inbound port
│       │   └── UpsertPubtatorBiologicalObjects.java                     # REMOVE
│       └── out/
│           └── messaging/
│               └── PubtatorObjectQueuePublisher.java                    # NEW outbound port
├── application/
│   ├── services/
│   │   ├── PubtatorBiologicalObjectService.java                         # MODIFY: upsert(PubtatorBiologicalObject)
│   │   └── impl/
│   │       └── PubtatorBiologicalObjectServiceImpl.java                 # MODIFY: single-object upsert(...)
│   └── usecase/
│       ├── EnqueuePubtatorBiologicalObjectsUseCase.java                 # NEW use case
│       ├── ProcessPubtatorBiologicalObjectUseCase.java                  # NEW use case
│       └── UpsertPubtatorBiologicalObjectsUseCase.java                  # REMOVE
└── infrastructure/
    └── adapters/
        ├── dtos/
        │   └── PubtatorObjectMessage.java                               # NEW record DTO
        ├── mappers/
        │   └── PubtatorMessageMapper.java                               # NEW static pure mapper
        ├── in/
        │   ├── AsyncPubtatorObjectsDispatcher.java                      # REMOVE
        │   ├── messaging/
        │   │   └── PubtatorObjectQueueConsumer.java                     # NEW @Incoming @Blocking consumer
        │   └── restcontrollers/
        │       └── BiologicalObjectController.java                      # MODIFY: inject EnqueuePubtatorBiologicalObjects
        └── out/
            └── messaging/
                └── RabbitMqPubtatorQueueAdapter.java                    # NEW @Channel Emitter adapter

src/test/java/com/biopatternsg/
├── application/
│   ├── services/impl/
│   │   └── PubtatorBiologicalObjectServiceImplTest.java                 # MODIFY for single-object upsert(...)
│   └── usecase/
│       ├── EnqueuePubtatorBiologicalObjectsUseCaseTest.java             # NEW unit tests
│       ├── ProcessPubtatorBiologicalObjectUseCaseTest.java              # NEW unit tests
│       └── UpsertPubtatorBiologicalObjectsUseCaseTest.java              # REMOVE
└── infrastructure/
    └── adapters/
        ├── in/
        │   ├── AsyncPubtatorObjectsDispatcherTest.java                  # REMOVE
        │   ├── messaging/
        │   │   └── PubtatorObjectQueueConsumerTest.java                 # NEW unit tests
        │   └── restcontrollers/
        │       └── BiologicalObjectControllerTest.java                  # MODIFY for EnqueuePubtatorBiologicalObjects
        ├── mappers/
        │   └── PubtatorMessageMapperTest.java                           # NEW unit tests
        └── out/
            └── messaging/
                └── RabbitMqPubtatorQueueAdapterTest.java                # NEW unit tests

.agents/
├── architecture.md                                                      # MODIFY Sections 2, 3, 5, 7
└── use_cases/
    ├── README.md                                                        # MODIFY index
    ├── EnqueuePubtatorBiologicalObjectsUseCase.md                       # NEW (English + Mermaid)
    ├── ProcessPubtatorBiologicalObjectUseCase.md                        # NEW (English + Mermaid)
    └── UpsertPubtatorBiologicalObjectsUseCase.md                        # REMOVE

.specify/memory/constitution.md                                          # MODIFY Tech Stack (add RabbitMQ)
```

**Structure Decision**: Single Quarkus Hexagonal microservice layout matching the existing repository structure (`domain`, `application`, `infrastructure`) with new `messaging` subpackages under `domain.port.out`, `infrastructure.adapters.in`, and `infrastructure.adapters.out` to cleanly isolate RabbitMQ concerns while preserving all ArchUnit naming and layer rules.

## Complexity Tracking

No Constitution Check violations; no justifications required.
