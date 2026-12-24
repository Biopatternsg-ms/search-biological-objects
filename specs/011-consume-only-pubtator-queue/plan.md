# Implementation Plan: Consumer-Only PubTator Biological Object Queue Processing

**Branch**: `011-consume-only-pubtator-queue` | **Date**: 2026-12-24 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/011-consume-only-pubtator-queue/spec.md`

## Summary

Refactor `search-biological-objects` from dual producer/consumer to strictly **consumer-only** for the PubTator RabbitMQ queue (`exchange-pubtator-objects` → `pubtator-objects-queue`), now that `pubmed-integration` publishes directly to RabbitMQ. Remove `POST /biological-object/pubtator`, `EnqueuePubtatorBiologicalObjects` + `EnqueuePubtatorBiologicalObjectsUseCase`, `PubtatorObjectQueuePublisher` + `RabbitMqPubtatorQueueAdapter`, unused DTOs/mapper methods, outgoing channel config (`mp.messaging.outgoing.pubtator-objects-out.*`), obsolete tests, and obsolete docs. Preserve the entire sequential consumer pipeline (`PubtatorObjectQueueConsumer` → `ProcessPubtatorBiologicalObject` → `PubtatorBiologicalObjectService.upsert`), reinforce defensive blank-name validation directly in `PubtatorObjectQueueConsumer`, and verify zero dangling routes in `krakend-gateway/krakend.json`.

## Technical Context

**Language/Version**: Java 21  
**Primary Dependencies**: Quarkus `3.31.4`, `quarkus-messaging-rabbitmq` (SmallRye Reactive Messaging — incoming channel only), `quarkus-rest-jackson`, `quarkus-mongodb-panache`, Lombok `1.18.36`  
**Storage**: MongoDB (`BiologicalObjectCollection`, `MinedObjectCollection`) + RabbitMQ durable consumer queue (`pubtator-objects-queue` bound to `exchange-pubtator-objects`)  
**Testing**: JUnit 5, Mockito, ArchUnit `1.4.1` (`ArchitectureLayerTest`, `DocumentationGovernanceTest`) — zero live RabbitMQ dependency during `./mvnw test`  
**Target Platform**: Linux server (JVM microservice in BioPatternsG ecosystem)  
**Project Type**: Backend microservice (Hexagonal Architecture)  
**Performance Goals**: Strictly sequential 1-at-a-time consumer execution (`max-inflight-messages=1`, `@Blocking`) to protect MongoDB and external biological APIs  
**Constraints**: Preserve consumer messaging contract 100% aligned with `pubmed-integration`; strict hexagonal boundaries; zero dead/orphan code or docs; deploy after `pubmed-integration` (`REQ-PUBMED-FEAT-02`)  
**Scale/Scope**: Cleanup refactoring inside `search-biological-objects` (removing 7 main files + 2 test files + 1 use-case doc, updating 6 main/config files + 3 test files + 3 doc files) plus read-only gateway verification

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principle | Status | Verification |
|-----------|--------|--------------|
| **I. Hexagonal Layer Isolation** | PASS | Removing producer ports/adapters leaves `domain.port.in.ProcessPubtatorBiologicalObject` pure with zero framework dependencies; `PubtatorObjectQueueConsumer` interacts with Application exclusively via `ProcessPubtatorBiologicalObject`. |
| **II. Use Cases & Application Services Encapsulation** | PASS | `ProcessPubtatorBiologicalObjectUseCase` remains the sole PubTator Use Case, delegating to `PubtatorBiologicalObjectService` interface. |
| **III. Zero Business Logic in Delivery & Outbound Adapters** | PASS | `BiologicalObjectController` becomes thinner (PubTator endpoint removed); `PubtatorObjectQueueConsumer` only performs defensive payload/blank-name validation, static mapping, and inbound port delegation. |
| **IV. Java 21 Clean Code & Method Discipline** | PASS | All remaining methods accept ≤ 3 parameters; constructor injection preserved; `PubtatorObjectMessage` record retains explicit `toString()` and null-safe immutable lists. |
| **V. Stateless Pure Mappers & Naming Conventions** | PASS | `BiologicalObjectDtoMapper` and `PubtatorMessageMapper` remain `public final` stateless utility classes with private constructors and zero CDI annotations. |
| **Governance & Quality Gates** | PASS | Removes orphan `.agents/use_cases/EnqueuePubtatorBiologicalObjectsUseCase.md` and synchronizes `.agents/use_cases/README.md`, `.agents/architecture.md`, and `README.md`. Verified via `./mvnw clean compile` and `./mvnw test -Dtest=ArchitectureLayerTest,DocumentationGovernanceTest`. |

**Post-Phase 1 Re-Check**: PASS — zero constitutional violations.

## Project Structure

### Documentation (this feature)

```text
specs/011-consume-only-pubtator-queue/
├── plan.md                                 # This file (/speckit-plan output)
├── research.md                             # Phase 0 decisions
├── data-model.md                           # Phase 1 consumer-only data model & state transitions
├── quickstart.md                           # Phase 1 verification & rollout guide
├── contracts/
│   └── pubtator-consumer-contract.md       # Phase 1 preserved consumer & retired producer contracts
└── checklists/
    └── requirements.md                     # Spec quality checklist
```

### Source Code Changes (repository root)

```text
src/main/resources/application.properties                                    # MODIFY: remove mp.messaging.outgoing.pubtator-objects-out.*
README.md                                                                    # MODIFY: remove POST /biological-object/pubtator & note consumer-only RabbitMQ

src/main/java/com/biopatternsg/
├── domain/port/
│   ├── in/
│   │   ├── EnqueuePubtatorBiologicalObjects.java                            # REMOVE
│   │   └── ProcessPubtatorBiologicalObject.java                             # PRESERVE
│   └── out/messaging/
│       └── PubtatorObjectQueuePublisher.java                                # REMOVE (and empty package)
├── application/usecase/
│   ├── EnqueuePubtatorBiologicalObjectsUseCase.java                         # REMOVE
│   └── ProcessPubtatorBiologicalObjectUseCase.java                          # PRESERVE
└── infrastructure/adapters/
    ├── dtos/
    │   ├── PubtatorBiologicalObjectRequest.java                             # REMOVE
    │   ├── PubtatorObjectsAcceptedResponse.java                             # REMOVE
    │   └── PubtatorObjectMessage.java                                       # PRESERVE
    ├── mappers/
    │   ├── BiologicalObjectDtoMapper.java                                   # MODIFY: remove pubtatorRequestToModel / pubtatorRequestListToModels
    │   └── PubtatorMessageMapper.java                                       # MODIFY: remove unused toMessage(...), keep toDomain(...)
    ├── in/
    │   ├── messaging/
    │   │   └── PubtatorObjectQueueConsumer.java                             # MODIFY: reinforce defensive blank-name guard
    │   └── restcontrollers/
    │       └── BiologicalObjectController.java                              # MODIFY: remove POST /pubtator & EnqueuePubtatorBiologicalObjects
    └── out/messaging/
        └── RabbitMqPubtatorQueueAdapter.java                                # REMOVE (and empty package)

src/test/java/com/biopatternsg/
├── application/usecase/
│   ├── EnqueuePubtatorBiologicalObjectsUseCaseTest.java                     # REMOVE
│   └── ProcessPubtatorBiologicalObjectUseCaseTest.java                      # PRESERVE
└── infrastructure/adapters/
    ├── in/
    │   ├── messaging/
    │   │   └── PubtatorObjectQueueConsumerTest.java                         # MODIFY: add blank-name guard test
    │   └── restcontrollers/
    │       └── BiologicalObjectControllerTest.java                          # MODIFY: remove POST /pubtator tests & mock
    ├── mappers/
    │   ├── BiologicalObjectDtoMapperTest.java                               # MODIFY: remove pubtatorRequestListToModels test
    │   └── PubtatorMessageMapperTest.java                                   # MODIFY: test toDomain(...) only
    └── out/messaging/
        └── RabbitMqPubtatorQueueAdapterTest.java                            # REMOVE

.agents/
├── architecture.md                                                          # MODIFY: Sections 2, 3, 5, 7 (consumer-only)
└── use_cases/
    ├── README.md                                                            # MODIFY: remove EnqueuePubtatorBiologicalObjectsUseCase entry
    ├── EnqueuePubtatorBiologicalObjectsUseCase.md                           # REMOVE
    └── ProcessPubtatorBiologicalObjectUseCase.md                            # PRESERVE (update producer note if needed)
```

**Structure Decision**: Cleanly removes the retired producer packages (`domain.port.out.messaging`, `infrastructure.adapters.out.messaging`) and HTTP endpoint artifacts while keeping the existing Hexagonal consumer architecture untouched.

## Complexity Tracking

No Constitution Check violations; no justifications required.
