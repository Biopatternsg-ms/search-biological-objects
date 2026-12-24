# Tasks: Consumer-Only PubTator Biological Object Queue Processing

**Input**: Design documents from `/specs/011-consume-only-pubtator-queue/`  
**Prerequisites**: `plan.md`, `spec.md`, `research.md`, `data-model.md`, `contracts/pubtator-consumer-contract.md`, `quickstart.md`

**Tests**: Unit tests and ArchUnit/DocumentationGovernance checks are explicitly required by `spec.md` (`FR-006`, `FR-008`, `SC-003`, `SC-004`).

**Organization**: Tasks are grouped by user story for clean, incremental verification.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies on incomplete tasks)
- **[Story]**: User story label (`[US1]`, `[US2]`, `[US3]`, `[US4]`)
- Exact repository-relative file paths included in every task description

---

## Phase 1: Setup (Configuration Cleanup)

**Purpose**: Remove the retired outgoing RabbitMQ producer channel configuration while preserving the consumer channel and test isolation settings.

- [X] T001 Remove `mp.messaging.outgoing.pubtator-objects-out.*` configuration block while preserving `rabbitmq-*`, `mp.messaging.incoming.pubtator-objects-in.*` (`max-inflight-messages=1`, `failure-strategy=reject`), and `%test.quarkus.rabbitmq.devservices.enabled=false` in `src/main/resources/application.properties`

---

## Phase 2: User Story 1 & User Story 2 — Remove Producer & HTTP Batch Submission While Preserving Consumer (Priority: P1) 🎯 MVP

**Goal**: Completely remove `POST /biological-object/pubtator` and the RabbitMQ producer side (ports, use case, adapter, DTOs, mapper methods, obsolete tests) while keeping the sequential consumer pipeline intact.

**Independent Test**: Verify producer/HTTP submission classes and tests are gone, `BiologicalObjectController` compiles with remaining endpoints intact, and `PubtatorMessageMapper.toDomain(...)` + `ProcessPubtatorBiologicalObjectUseCase` + `PubtatorBiologicalObjectServiceImpl` tests pass.

- [X] T002 [P] [US2] Remove `POST /biological-object/pubtator` (`upsertPubtatorObjects`), `EnqueuePubtatorBiologicalObjects` field, and unused PubTator imports from `src/main/java/com/biopatternsg/infrastructure/adapters/in/restcontrollers/BiologicalObjectController.java`
- [X] T003 [P] [US2] Remove `pubtatorRequestToModel(...)`, `pubtatorRequestListToModels(...)`, and unused imports from `src/main/java/com/biopatternsg/infrastructure/adapters/mappers/BiologicalObjectDtoMapper.java`
- [X] T004 [P] [US2] Remove unused `toMessage(PubtatorBiologicalObject)` method while preserving null-safe `toDomain(PubtatorObjectMessage)` in `src/main/java/com/biopatternsg/infrastructure/adapters/mappers/PubtatorMessageMapper.java`
- [X] T005 [P] [US2] Delete retired producer and HTTP DTO files (`src/main/java/com/biopatternsg/domain/port/in/EnqueuePubtatorBiologicalObjects.java`, `src/main/java/com/biopatternsg/application/usecase/EnqueuePubtatorBiologicalObjectsUseCase.java`, `src/main/java/com/biopatternsg/domain/port/out/messaging/PubtatorObjectQueuePublisher.java`, `src/main/java/com/biopatternsg/infrastructure/adapters/out/messaging/RabbitMqPubtatorQueueAdapter.java`, `src/main/java/com/biopatternsg/infrastructure/adapters/dtos/PubtatorBiologicalObjectRequest.java`, `src/main/java/com/biopatternsg/infrastructure/adapters/dtos/PubtatorObjectsAcceptedResponse.java`) and empty outbound `messaging` directories
- [X] T006 [P] [US2] Delete retired producer unit tests (`src/test/java/com/biopatternsg/application/usecase/EnqueuePubtatorBiologicalObjectsUseCaseTest.java`, `src/test/java/com/biopatternsg/infrastructure/adapters/out/messaging/RabbitMqPubtatorQueueAdapterTest.java`) and empty outbound `messaging` test directory
- [X] T007 [P] [US2] Remove `POST /biological-object/pubtator` unit tests and `EnqueuePubtatorBiologicalObjects` mock from `src/test/java/com/biopatternsg/infrastructure/adapters/in/restcontrollers/BiologicalObjectControllerTest.java`
- [X] T008 [P] [US2] Remove `pubtatorRequestListToModels` test and unused imports from `src/test/java/com/biopatternsg/infrastructure/adapters/mappers/BiologicalObjectDtoMapperTest.java`
- [X] T009 [P] [US1] Update `src/test/java/com/biopatternsg/infrastructure/adapters/mappers/PubtatorMessageMapperTest.java` to test `toDomain(PubtatorObjectMessage)` (null input, valid mapping, null list normalization)

**Checkpoint**: Service is consumer-only at the code and configuration level.

---

## Phase 3: User Story 3 — Defensive Consumer Validation Against External Producers (Priority: P2)

**Goal**: Explicitly guard `PubtatorObjectQueueConsumer#consume(JsonObject payload)` against null or blank `message.name()` in addition to null/malformed payloads so invalid external messages from `pubmed-integration` are safely logged and skipped.

**Independent Test**: Run `PubtatorObjectQueueConsumerTest` covering valid payload, null payload, malformed JSON, null/blank `name`, and runtime exceptions from `ProcessPubtatorBiologicalObject`.

- [X] T010 [US3] Reinforce `PubtatorObjectQueueConsumer#consume(JsonObject payload)` to guard against `message == null || message.name() == null || message.name().isBlank()` (logging a warning and returning without invoking `ProcessPubtatorBiologicalObject`) in `src/main/java/com/biopatternsg/infrastructure/adapters/in/messaging/PubtatorObjectQueueConsumer.java`
- [X] T011 [US3] Add unit tests in `src/test/java/com/biopatternsg/infrastructure/adapters/in/messaging/PubtatorObjectQueueConsumerTest.java` verifying payloads with missing or blank `name` are skipped without invoking `ProcessPubtatorBiologicalObject`

**Checkpoint**: Consumer boundary defensively handles all invalid external payloads.

---

## Phase 4: User Story 4 — Governance, Documentation & Gateway Alignment (Priority: P3)

**Goal**: Remove orphan Use Case docs, synchronize `.agents/use_cases/README.md`, `.agents/architecture.md`, and `README.md` with consumer-only RabbitMQ processing, and verify `krakend-gateway/krakend.json` has no dangling `/biological-object/pubtator` route.

**Independent Test**: Verify `DocumentationGovernanceTest` passes with zero orphan docs and zero references to `POST /biological-object/pubtator` or `pubtator-objects-out` remain.

- [X] T012 [P] [US4] Delete `.agents/use_cases/EnqueuePubtatorBiologicalObjectsUseCase.md` and remove its index row from `.agents/use_cases/README.md`
- [X] T013 [P] [US4] Update Sections 2, 3, 5, and 7 of `.agents/architecture.md` to reflect consumer-only RabbitMQ processing (`PubtatorObjectQueueConsumer` + `ProcessPubtatorBiologicalObjectUseCase`) and remove producer/outgoing channel references
- [X] T014 [P] [US4] Update `README.md` to remove `POST /biological-object/pubtator` from the REST API overview and document consumer-only RabbitMQ processing (`pubtator-objects-in`)
- [X] T015 [P] [US4] Confirm `services/krakend-gateway/krakend.json` has no dangling route pointing to `/biological-object/pubtator`

**Checkpoint**: Documentation, governance, and gateway routing are fully synchronized.

---

## Phase 5: Polish & Cross-Cutting Verification

**Purpose**: Verify zero lingering retired references and pass all Maven compilation, ArchUnit, Documentation Governance, and unit test gates without a live RabbitMQ broker.

- [X] T016 Verify zero remaining references in `src/`, `.agents/`, and `README.md` to `pubtator-objects-out`, `EnqueuePubtatorBiologicalObjects`, `PubtatorObjectQueuePublisher`, `RabbitMqPubtatorQueueAdapter`, `PubtatorBiologicalObjectRequest`, `PubtatorObjectsAcceptedResponse`, or `/biological-object/pubtator`
- [X] T017 Run `JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./mvnw clean compile && JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./mvnw test -Dtest=ArchitectureLayerTest,DocumentationGovernanceTest && JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./mvnw test` and confirm 0 failures/errors

---

## Dependencies & Execution Order

- **Phase 1 (`T001`)**: Independent configuration cleanup.
- **Phase 2 (`T002`–`T009`)**: All tasks touch separate files and can run in parallel.
- **Phase 3 (`T010` → `T011`)**: Defensive consumer guard followed by its unit test.
- **Phase 4 (`T012`–`T015`)**: All documentation and gateway checks can run in parallel.
- **Phase 5 (`T016` → `T017`)**: Final cleanliness grep and Maven compilation/ArchUnit/governance/unit test gates.
