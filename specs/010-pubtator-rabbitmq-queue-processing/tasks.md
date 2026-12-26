# Tasks: Durable Queue-Based Processing for PubTator Biological Objects

**Input**: Design documents from `/specs/010-pubtator-rabbitmq-queue-processing/`  
**Prerequisites**: `plan.md`, `spec.md`, `research.md`, `data-model.md`, `contracts/pubtator-queue-contract.md`, `quickstart.md`

**Tests**: Unit tests and ArchUnit/DocumentationGovernance checks are explicitly required by `spec.md` (`FR-012`, `SC-006`) and included per user story.

**Organization**: Tasks are grouped by user story to enable independent implementation and testing of each increment.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies on incomplete tasks)
- **[Story]**: User story label (`[US1]`, `[US2]`, `[US3]`, `[US4]`)
- Exact repository-relative file paths included in every task description

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Add RabbitMQ messaging extension and configure durable producer/consumer channels and test profile isolation.

- [X] T001 Add `io.quarkus:quarkus-messaging-rabbitmq` dependency (managed by `quarkus-bom`) in `pom.xml`
- [X] T002 Configure RabbitMQ connection (`RABBIT_HOST`, `RABBIT_PORT`, `RABBIT_USER`, `RABBIT_PASSWORD`), durable outgoing channel `pubtator-objects-out` (`exchange-pubtator-objects`, routing key `pubtator-objects-queue`), durable sequential incoming channel `pubtator-objects-in` (`pubtator-objects-queue`, `max-inflight-messages=1`, `failure-strategy=reject`), and `%test.quarkus.rabbitmq.devservices.enabled=false` in `src/main/resources/application.properties`

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Shared immutable messaging DTO and stateless static mapper required by both producer (US1) and consumer (US2/US3).

**⚠️ CRITICAL**: Complete before starting User Story implementation phases.

- [X] T003 [P] Create immutable Java record `PubtatorObjectMessage(String name, List<String> biotypes, List<String> synonyms)` with defensive empty lists (`List.of()`) when `biotypes` or `synonyms` is null in `src/main/java/com/biopatternsg/infrastructure/adapters/dtos/PubtatorObjectMessage.java`
- [X] T004 [P] Create stateless `public final` static utility mapper `PubtatorMessageMapper` (private constructor, zero CDI annotations, null-safe `toMessage(PubtatorBiologicalObject)` and `toDomain(PubtatorObjectMessage)`) in `src/main/java/com/biopatternsg/infrastructure/adapters/mappers/PubtatorMessageMapper.java`
- [X] T005 [P] Create unit tests for `PubtatorMessageMapper` covering null inputs, null/empty list normalization, and round-trip mapping in `src/test/java/com/biopatternsg/infrastructure/adapters/mappers/PubtatorMessageMapperTest.java`

**Checkpoint**: RabbitMQ extension, channel config, message DTO, and static mapper are ready.

---

## Phase 3: User Story 1 - Durable Queue-Based Ingestion of PubTator Batches (Priority: P1) 🎯 MVP

**Goal**: Preserve the `POST /biological-object/pubtator` `202 Accepted` contract while enqueuing each valid `PubtatorBiologicalObject` individually onto RabbitMQ, skipping null/blank names, isolating per-item publish failures, and returning `totalObjects` equal to only the count of successfully enqueued items.

**Independent Test**: Submit valid, mixed (valid + blank name), empty/null, and partial-publish-failure batches to `BiologicalObjectController` / `EnqueuePubtatorBiologicalObjectsUseCase`; verify immediate `202 Accepted`, zero catalog/external calls, one message published per valid item, and accurate `totalObjects` count.

### Implementation for User Story 1

- [X] T006 [P] [US1] Create domain inbound port `EnqueuePubtatorBiologicalObjects` declaring `int execute(List<PubtatorBiologicalObject> pubtatorObjects)` with zero framework imports in `src/main/java/com/biopatternsg/domain/port/in/EnqueuePubtatorBiologicalObjects.java`
- [X] T007 [P] [US1] Create domain outbound port `PubtatorObjectQueuePublisher` declaring `void publish(PubtatorBiologicalObject pubtatorObject)` with zero framework imports in `src/main/java/com/biopatternsg/domain/port/out/messaging/PubtatorObjectQueuePublisher.java`
- [X] T008 [US1] Implement `EnqueuePubtatorBiologicalObjectsUseCase` (`@ApplicationScoped`, `@RequiredArgsConstructor`, `@Slf4j`) returning `0` on null/empty input, skipping items with null/blank `name` (warning log), publishing each valid item individually via `PubtatorObjectQueuePublisher`, catching/logging per-item publishing failures while continuing remaining items, emitting a structured summary log (`enqueued`, `skipped`, `failed`), and returning only the count of successfully enqueued items in `src/main/java/com/biopatternsg/application/usecase/EnqueuePubtatorBiologicalObjectsUseCase.java`
- [X] T009 [US1] Implement `RabbitMqPubtatorQueueAdapter` (`@ApplicationScoped`, `@Slf4j`, constructor injection of `@Channel("pubtator-objects-out") Emitter<PubtatorObjectMessage>`) mapping via `PubtatorMessageMapper.toMessage(...)`, awaiting publish completion (`send(message).toCompletableFuture().join()`), and logging any publishing failure in `src/main/java/com/biopatternsg/infrastructure/adapters/out/messaging/RabbitMqPubtatorQueueAdapter.java`
- [X] T010 [US1] Refactor `BiologicalObjectController` to remove `AsyncPubtatorObjectsDispatcher`, inject `EnqueuePubtatorBiologicalObjects`, invoke `enqueuePubtatorBiologicalObjects.execute(...)`, and return `202 Accepted` with `PubtatorObjectsAcceptedResponse` containing the returned enqueued count in `src/main/java/com/biopatternsg/infrastructure/adapters/in/restcontrollers/BiologicalObjectController.java`

### Tests for User Story 1

- [X] T011 [P] [US1] Create unit tests for `EnqueuePubtatorBiologicalObjectsUseCase` covering valid batch enqueuing, null/empty batch (`0`), blank-name skipping, and mid-batch publish failure isolation with accurate returned count in `src/test/java/com/biopatternsg/application/usecase/EnqueuePubtatorBiologicalObjectsUseCaseTest.java`
- [X] T012 [P] [US1] Create unit tests for `RabbitMqPubtatorQueueAdapter` covering successful message emission, null item handling, and broker publish failure logging/propagation in `src/test/java/com/biopatternsg/infrastructure/adapters/out/messaging/RabbitMqPubtatorQueueAdapterTest.java`
- [X] T013 [P] [US1] Update `BiologicalObjectControllerTest` to verify `POST /biological-object/pubtator` delegates exclusively to `EnqueuePubtatorBiologicalObjects` and returns `202 Accepted` with the enqueued `totalObjects` count in `src/test/java/com/biopatternsg/infrastructure/adapters/in/restcontrollers/BiologicalObjectControllerTest.java`

**Checkpoint**: User Story 1 (producer side) is independently functional and unit-tested.

---

## Phase 4: User Story 2 - Strictly Sequential Single-Object Resolution & Enrichment (Priority: P1)

**Goal**: Dequeue and resolve one `PubtatorBiologicalObject` at a time (`@Incoming("pubtator-objects-in")`, `@Blocking`, `@ActivateRequestContext`) through `ProcessPubtatorBiologicalObjectUseCase` → `PubtatorBiologicalObjectService.upsert(...)`, preserving all existing local synonym matching, external resolution, duplicate prevention (`id != null`), and fault-tolerant Gene Ontology & MeSH tree construction rules.

**Independent Test**: Invoke `PubtatorObjectQueueConsumer`, `ProcessPubtatorBiologicalObjectUseCase`, and `PubtatorBiologicalObjectServiceImpl.upsert(...)` with local synonym matches, canonically matched existing entities, genuinely new entities, and null/blank items; verify exact single-object resolution behavior with zero duplicates.

### Implementation for User Story 2

- [X] T014 [P] [US2] Create domain inbound port `ProcessPubtatorBiologicalObject` declaring `void execute(PubtatorBiologicalObject pubtatorObject)` with zero framework imports in `src/main/java/com/biopatternsg/domain/port/in/ProcessPubtatorBiologicalObject.java`
- [X] T015 [US2] Refactor `PubtatorBiologicalObjectService` interface from `upsertAll(List<PubtatorBiologicalObject>)` to single-object `void upsert(PubtatorBiologicalObject pubtatorObject)` in `src/main/java/com/biopatternsg/application/services/PubtatorBiologicalObjectService.java`
- [X] T016 [US2] Refactor `PubtatorBiologicalObjectServiceImpl` to implement single-object `upsert(PubtatorBiologicalObject pubtatorObject)` preserving exact case-insensitive synonym lookup, `synonyms`/`biotypes` merge, external search fallback, `resolved.getId() != null` update (duplicate prevention), `save` + fault-tolerant Gene Ontology & MeSH tree builds, and per-object outcome logging in `src/main/java/com/biopatternsg/application/services/impl/PubtatorBiologicalObjectServiceImpl.java`
- [X] T017 [US2] Implement `ProcessPubtatorBiologicalObjectUseCase` (`@ApplicationScoped`, `@RequiredArgsConstructor`, `@Slf4j`) validating non-null item and non-blank `name` (logging warning on invalid input) before delegating to `PubtatorBiologicalObjectService.upsert(pubtatorObject)` in `src/main/java/com/biopatternsg/application/usecase/ProcessPubtatorBiologicalObjectUseCase.java`
- [X] T018 [US2] Implement `PubtatorObjectQueueConsumer` (`@ApplicationScoped`, `@RequiredArgsConstructor`, `@Slf4j`) with `@Incoming("pubtator-objects-in")`, `@Blocking`, and `@ActivateRequestContext` converting incoming `io.vertx.core.json.JsonObject` to `PubtatorObjectMessage` and `PubtatorBiologicalObject` via `PubtatorMessageMapper` and delegating exclusively to `ProcessPubtatorBiologicalObject.execute(...)` in `src/main/java/com/biopatternsg/infrastructure/adapters/in/messaging/PubtatorObjectQueueConsumer.java`

### Tests for User Story 2

- [X] T019 [P] [US2] Update `PubtatorBiologicalObjectServiceImplTest` for single-object `upsert(...)` covering local synonym match (single and multiple), external resolution returning existing `id != null`, genuinely new entity save + Gene Ontology & MeSH tree builds, null search result, and fault-tolerant ontology failures in `src/test/java/com/biopatternsg/application/services/impl/PubtatorBiologicalObjectServiceImplTest.java`
- [X] T020 [P] [US2] Create unit tests for `ProcessPubtatorBiologicalObjectUseCase` covering valid object delegation and null/blank `name` guard in `src/test/java/com/biopatternsg/application/usecase/ProcessPubtatorBiologicalObjectUseCaseTest.java`

**Checkpoint**: User Story 2 (sequential consumer + single-object upsert) is independently functional and unit-tested.

---

## Phase 5: User Story 3 - Queue Fault Isolation & Non-Blocking Error Handling (Priority: P2)

**Goal**: Ensure malformed JSON payloads, null payloads, and unexpected runtime exceptions during message consumption are caught, logged, and never trigger infinite redelivery loops that stall the sequential queue.

**Independent Test**: Feed null payloads, malformed JSON payloads, and runtime exceptions from `ProcessPubtatorBiologicalObject` into `PubtatorObjectQueueConsumer`; verify errors are logged and no uncaught exception escapes to loop/stall subsequent messages.

### Implementation & Tests for User Story 3

- [X] T021 [US3] Harden `PubtatorObjectQueueConsumer` with null-payload guard and `try/catch (Exception e)` around `JsonObject.mapTo(PubtatorObjectMessage.class)` and `ProcessPubtatorBiologicalObject.execute(...)` so malformed payloads and unexpected processing failures are logged and swallowed cleanly (paired with `failure-strategy=reject` at connector level) in `src/main/java/com/biopatternsg/infrastructure/adapters/in/messaging/PubtatorObjectQueueConsumer.java`
- [X] T022 [P] [US3] Create unit tests for `PubtatorObjectQueueConsumer` covering valid `JsonObject` consumption, null payload handling, malformed JSON deserialization failure isolation, and runtime exception isolation from `ProcessPubtatorBiologicalObject` in `src/test/java/com/biopatternsg/infrastructure/adapters/in/messaging/PubtatorObjectQueueConsumerTest.java`

**Checkpoint**: Queue consumer fault isolation is verified and tested.

---

## Phase 6: User Story 4 - Removal of Legacy In-Memory Dispatch & Governance Synchronization (Priority: P3)

**Goal**: Remove all superseded in-memory batch dispatch artifacts and synchronize `.agents/use_cases/`, `.agents/architecture.md`, `.specify/memory/constitution.md`, and `README.md` to pass `DocumentationGovernanceTest` and keep operator documentation accurate.

**Independent Test**: Verify zero remaining references to `AsyncPubtatorObjectsDispatcher` / `UpsertPubtatorBiologicalObjects*`, and verify `DocumentationGovernanceTest` passes with zero orphan or missing Use Case docs.

### Cleanup & Documentation Synchronization

- [X] T023 [P] [US4] Delete superseded classes, tests, and docs: `src/main/java/com/biopatternsg/infrastructure/adapters/in/AsyncPubtatorObjectsDispatcher.java`, `src/main/java/com/biopatternsg/domain/port/in/UpsertPubtatorBiologicalObjects.java`, `src/main/java/com/biopatternsg/application/usecase/UpsertPubtatorBiologicalObjectsUseCase.java`, `src/test/java/com/biopatternsg/infrastructure/adapters/in/AsyncPubtatorObjectsDispatcherTest.java`, `src/test/java/com/biopatternsg/application/usecase/UpsertPubtatorBiologicalObjectsUseCaseTest.java`, and `.agents/use_cases/UpsertPubtatorBiologicalObjectsUseCase.md`
- [X] T024 [P] [US4] Create English Use Case documentation (contracts, flow, failure scenarios, and Mermaid `sequenceDiagram`) in `.agents/use_cases/EnqueuePubtatorBiologicalObjectsUseCase.md`
- [X] T025 [P] [US4] Create English Use Case documentation (contracts, flow, failure scenarios, and Mermaid `sequenceDiagram`) in `.agents/use_cases/ProcessPubtatorBiologicalObjectUseCase.md`
- [X] T026 [P] [US4] Update Use Case index (add `EnqueuePubtatorBiologicalObjectsUseCase.md` and `ProcessPubtatorBiologicalObjectUseCase.md`; remove `UpsertPubtatorBiologicalObjectsUseCase.md`) in `.agents/use_cases/README.md`
- [X] T027 [P] [US4] Update architecture diagram (Section 2), package tree (Section 3), Use Case inventory (Section 5), and RabbitMQ messaging integration (Section 7) in `.agents/architecture.md`
- [X] T028 [P] [US4] Update Technology & Integration Constraints with RabbitMQ in `.specify/memory/constitution.md` and add RabbitMQ prerequisite plus `RABBIT_HOST`, `RABBIT_PORT`, `RABBIT_USER`, `RABBIT_PASSWORD` to Environment Configuration in `README.md`

**Checkpoint**: Legacy code removed and all governance documentation synchronized.

---

## Phase 7: Polish & Cross-Cutting Verification

**Purpose**: Run mandatory Maven compilation, ArchUnit, Documentation Governance, and full unit test gates.

- [X] T029 Run `./mvnw clean compile` to verify clean Java 21 compilation and refresh `target/classes`
- [X] T030 Run `./mvnw test -Dtest=ArchitectureLayerTest,DocumentationGovernanceTest` to verify zero architectural, naming, mapper, or documentation governance violations
- [X] T031 Run full `./mvnw test` suite and verify all unit tests pass without a live RabbitMQ broker per `specs/010-pubtator-rabbitmq-queue-processing/quickstart.md`

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phase 1 (Setup)**: Starts immediately (`T001` → `T002`).
- **Phase 2 (Foundational)**: Depends on Phase 1; `T003`, `T004`, `T005` can run in parallel.
- **Phase 3 (US1 - Producer)** & **Phase 4 (US2 - Consumer)**: Both depend on Phase 2 and can proceed in parallel or sequentially (P1 → P1).
- **Phase 5 (US3 - Fault Isolation)**: Depends on `T018` (consumer creation in Phase 4).
- **Phase 6 (US4 - Cleanup & Docs)**: `T023` depends on `T010` and `T015` (no remaining references to removed classes); `T024`–`T028` can run in parallel.
- **Phase 7 (Verification)**: Depends on all implementation, cleanup, and documentation tasks being complete (`T029` → `T030` → `T031`).

### Parallel Opportunities

- **Foundational**: `T003`, `T004`, `T005` in parallel.
- **US1**: `T006` + `T007` in parallel; then `T008` + `T009` in parallel; then `T011` + `T012` + `T013` in parallel.
- **US2**: `T014` + `T015` in parallel; then `T019` + `T020` in parallel.
- **US4**: `T023`, `T024`, `T025`, `T026`, `T027`, `T028` all touch independent files and can run in parallel.

### Implementation Strategy

1. **MVP First**: Complete Phases 1–3 (`T001`–`T013`) to enable durable per-object enqueuing on `POST /biological-object/pubtator`.
2. **Core Sequential Processing**: Complete Phase 4 (`T014`–`T020`) to enable strictly sequential 1-at-a-time consumption and biological object resolution.
3. **Resilience & Governance**: Complete Phases 5–6 (`T021`–`T028`) to harden consumer error isolation, remove legacy in-memory dispatch, and synchronize documentation.
4. **Final Quality Gates**: Complete Phase 7 (`T029`–`T031`) to verify compilation, ArchUnit, Documentation Governance, and full unit test suite.
