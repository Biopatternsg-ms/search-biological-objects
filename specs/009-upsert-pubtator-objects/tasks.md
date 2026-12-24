# Tasks: Upsert Biological Objects from PubTator

**Input**: Design documents from `/specs/009-upsert-pubtator-objects/`  
**Prerequisites**: [plan.md](plan.md), [spec.md](spec.md), [research.md](research.md), [data-model.md](data-model.md), [contracts/pubtator-upsert-api.yaml](contracts/pubtator-upsert-api.yaml), [quickstart.md](quickstart.md)

**Tests**: Included per acceptance criteria and governance gates (JUnit 5 + Mockito + ArchUnit `ArchitectureLayerTest` & `DocumentationGovernanceTest`).

**Organization**: Tasks are grouped by user story to enable independent implementation and testing of each story.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (e.g., `US1`, `US2`, `US3`, `US4`)
- Exact file paths are included in every task description.

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Verify baseline compilation and governance test gates before making changes.

- [X] T001 Verify baseline compilation and governance tests pass via `./mvnw clean compile` and `./mvnw test -Dtest=ArchitectureLayerTest,DocumentationGovernanceTest`

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Core domain, port, and MongoDB persistence foundations required before any user story can be completed.

**⚠️ CRITICAL**: No user story work can begin until this phase is complete.

- [X] T002 [P] Add `private List<String> biotypes;` and null-safe `addBiotypes(Collection<String> newBiotypes)` (ignore `null`/blank entries, trim whitespace, normalize to `UPPERCASE` with `Locale.ROOT`, deduplicate case-insensitively, initialize mutable `ArrayList` when `null` or immutable) in `src/main/java/com/biopatternsg/domain/models/BiologicalObject.java`
- [X] T003 [P] Create immutable domain input record `PubtatorBiologicalObject(String name, List<String> biotypes, List<String> synonyms)` in `src/main/java/com/biopatternsg/domain/models/PubtatorBiologicalObject.java`
- [X] T004 [P] Create inbound port `UpsertPubtatorBiologicalObjects` with `void execute(List<PubtatorBiologicalObject> pubtatorObjects)` in `src/main/java/com/biopatternsg/domain/port/in/UpsertPubtatorBiologicalObjects.java`
- [X] T005 [P] Add `List<BiologicalObject> findBySynonymIgnoreCase(String synonym)` to outbound port `src/main/java/com/biopatternsg/domain/port/out/repositories/BiologicalObjectRepository.java`
- [X] T006 [P] Add `private List<String> biotypes;` to `src/main/java/com/biopatternsg/infrastructure/mongo_db/collections/BiologicalObjectCollection.java` and map `biotypes` bidirectionally with null safety in `src/main/java/com/biopatternsg/infrastructure/mongo_db/mappers/BiologicalObjectMapper.java`
- [X] T007 Implement case-insensitive exact synonym lookup using anchored `Pattern.quote(synonym.trim())` regex (`{'synonyms': {$regex: ?1, $options: 'i'}}`) in `src/main/java/com/biopatternsg/infrastructure/mongo_db/repositories/BiologicalObjectRepositoryDB.java` and delegate (returning `List.of()` on `null`/blank input) in `src/main/java/com/biopatternsg/infrastructure/adapters/out/repositories/BiologicalObjectRepositoryAdapter.java`

**Checkpoint**: Foundation ready — user story implementation can now begin.

---

## Phase 3: User Story 1 - Asynchronous Batch Ingestion & Local Deduplication of PubTator Entities (Priority: P1) 🎯 MVP

**Goal**: Accept batches of PubTator biological objects at `POST /biological-object/pubtator` with immediate `202 Accepted` (`PubtatorObjectsAcceptedResponse`), short-circuit background dispatch on empty/null batches (`totalObjects: 0`), propagate request/session context asynchronously, and update existing local records matched case-insensitively by synonym with missing synonyms and biotypes.

**Independent Test**: Submit a batch whose names match existing local biological objects (including uppercase vs. lowercase) and an empty batch (`[]`); verify immediate `202 Accepted` with accurate `totalObjects`, no background dispatch on empty batch, and updated `synonyms`/`biotypes` on matched local objects without invoking external search or ontology services.

### Implementation for User Story 1

- [X] T008 [P] [US1] Create `PubtatorBiologicalObjectRequest(String name, List<String> biotypes, List<String> synonyms)` Java `record` in `src/main/java/com/biopatternsg/infrastructure/adapters/dtos/PubtatorBiologicalObjectRequest.java`
- [X] T009 [P] [US1] Create `PubtatorObjectsAcceptedResponse(String message, int totalObjects)` Java `record` in `src/main/java/com/biopatternsg/infrastructure/adapters/dtos/PubtatorObjectsAcceptedResponse.java`
- [X] T010 [US1] Add static pure mapping methods `pubtatorRequestToModel` and `pubtatorRequestListToModels` (returning `List.of()` when input is `null` or empty, filtering `null` elements safely) in `src/main/java/com/biopatternsg/infrastructure/adapters/mappers/BiologicalObjectDtoMapper.java`
- [X] T011 [P] [US1] Create `PubtatorBiologicalObjectService` interface with `void upsertAll(List<PubtatorBiologicalObject> pubtatorObjects)` in `src/main/java/com/biopatternsg/application/services/PubtatorBiologicalObjectService.java`
- [X] T012 [US1] Implement `UpsertPubtatorBiologicalObjectsUseCase` (`@ApplicationScoped`, `@RequiredArgsConstructor`, early return when input list is `null` or empty, delegating to `PubtatorBiologicalObjectService`) in `src/main/java/com/biopatternsg/application/usecase/UpsertPubtatorBiologicalObjectsUseCase.java`
- [X] T013 [US1] Implement `PubtatorBiologicalObjectServiceImpl` local synonym match flow (`findBySynonymIgnoreCase(item.name())`, merging `item.name()` + `item.synonyms()` via `addSynonyms` and `item.biotypes()` via `addBiotypes` for each matched object, and calling `biologicalObjectRepository.update(matched)` without external search or ontology calls) in `src/main/java/com/biopatternsg/application/services/impl/PubtatorBiologicalObjectServiceImpl.java`
- [X] T014 [US1] Create `AsyncPubtatorObjectsDispatcher` (`@Slf4j`, `@ApplicationScoped`, `@RequiredArgsConstructor`) copying `SessionUtil` into `MultivaluedHashMap`, returning early without spawning a background task when `pubtatorObjects` is `null` or empty, and otherwise running `CompletableFuture.runAsync` with ArC `ManagedContext` activation/termination and `UpsertPubtatorBiologicalObjects.execute(...)` in `src/main/java/com/biopatternsg/infrastructure/adapters/in/AsyncPubtatorObjectsDispatcher.java`
- [X] T015 [US1] Add `POST /biological-object/pubtator` endpoint (`@ActivateRequestContext`, OpenAPI `@Operation` and `@APIResponse(responseCode = "202", ...)`, zero `if/else` or async boilerplate, mapping via `BiologicalObjectDtoMapper`, dispatching via `AsyncPubtatorObjectsDispatcher`, returning `Response.accepted(new PubtatorObjectsAcceptedResponse(...))`) in `src/main/java/com/biopatternsg/infrastructure/adapters/in/restcontrollers/BiologicalObjectController.java`

### Tests for User Story 1

- [X] T016 [P] [US1] Add unit tests covering case-insensitive regex escaping, empty-batch short-circuit and async context propagation, use-case precondition/delegation, and controller `202 Accepted` response & mapping in `src/test/java/com/biopatternsg/infrastructure/adapters/out/repositories/BiologicalObjectRepositoryAdapterTest.java`, `src/test/java/com/biopatternsg/infrastructure/adapters/in/AsyncPubtatorObjectsDispatcherTest.java`, `src/test/java/com/biopatternsg/application/usecase/UpsertPubtatorBiologicalObjectsUseCaseTest.java`, and `src/test/java/com/biopatternsg/infrastructure/adapters/in/restcontrollers/BiologicalObjectControllerTest.java`

**Checkpoint**: User Story 1 (MVP) is independently functional and testable.

---

## Phase 4: User Story 2 - External Resolution, Duplicate Prevention & Ontology Enrichment for New Entities (Priority: P1)

**Goal**: When no local synonym match exists, resolve the entity via `BiologicalObjectSearchService.request(...)` using `item.name()` as `symbol`, merge incoming synonyms and biotypes, update in place when `resolved.getId() != null`, and persist + trigger Gene Ontology and MeSH tree builds when `resolved.getId() == null`.

**Independent Test**: Run `PubtatorBiologicalObjectServiceImpl.upsertAll(...)` with two unmatched items—one resolving to a new object (`id == null`) and one resolving to an existing local object (`id != null`)—and verify `save` + `buildGeneOntologyTree` + `buildMeshOntologyTree` for the new object and `update` (without `save` or ontology calls) for the existing object.

### Implementation for User Story 2

- [X] T017 [US2] Extend `PubtatorBiologicalObjectServiceImpl` to handle unmatched synonym items by calling `biologicalObjectSearchService.request(BiologicalObjectConfig.builder().symbol(item.name()).build())`, merging `item.name()` + `item.synonyms()` and `item.biotypes()`, updating via `biologicalObjectRepository.update(resolved)` when `resolved.getId() != null`, and saving via `biologicalObjectRepository.save(resolved)` followed by `ontologiesService.buildGeneOntologyTree(saved.getGeneOntology())` and `ontologiesService.buildMeshOntologyTree(saved)` when `resolved.getId() == null` in `src/main/java/com/biopatternsg/application/services/impl/PubtatorBiologicalObjectServiceImpl.java`

### Tests for User Story 2

- [X] T018 [P] [US2] Create unit tests covering local synonym match update, unmatched new entity resolution + save + GO/MeSH ontology builds, and chain-resolved existing local object (`id != null`) update without duplicates in `src/test/java/com/biopatternsg/application/services/impl/PubtatorBiologicalObjectServiceImplTest.java`

**Checkpoint**: User Stories 1 and 2 are both functional and independently testable.

---

## Phase 5: User Story 3 - Biotype Support Across Storage & Detailed Views (Priority: P2)

**Goal**: Expose persisted `biotypes` in `BiologicalObjectDetailDTO` while keeping `BiologicalObjectDTO` summary views and synonym-search endpoints unchanged, with complete unit test coverage for `addBiotypes` normalization and persistence/delivery mappers.

**Independent Test**: Verify `BiologicalObject.addBiotypes(...)` trims, uppercases, filters null/blank values, and deduplicates case-insensitively, and verify `BiologicalObjectMapper` and `BiologicalObjectDtoMapper.toDetailDto(...)` preserve `biotypes` end-to-end while `BiologicalObjectDTO` remains unchanged.

### Implementation for User Story 3

- [X] T019 [US3] Add `List<String> biotypes` to `src/main/java/com/biopatternsg/infrastructure/adapters/dtos/BiologicalObjectDetailDTO.java` and map `model.getBiotypes()` in `BiologicalObjectDtoMapper.toDetailDto(...)` in `src/main/java/com/biopatternsg/infrastructure/adapters/mappers/BiologicalObjectDtoMapper.java` (leaving `BiologicalObjectDTO` unchanged)

### Tests for User Story 3

- [X] T020 [P] [US3] Create unit tests for `BiologicalObject.addBiotypes(...)` (trimming, `UPPERCASE` normalization, `null`/blank filtering, case-insensitive deduplication, immutable list handling) in `src/test/java/com/biopatternsg/domain/models/BiologicalObjectTest.java`
- [X] T021 [P] [US3] Update persistence and delivery mapper unit tests for bidirectional `biotypes` mapping and PubTator request mapping in `src/test/java/com/biopatternsg/infrastructure/mongo_db/mappers/PersistenceMappersTest.java` and `src/test/java/com/biopatternsg/infrastructure/adapters/mappers/BiologicalObjectDtoMapperTest.java`

**Checkpoint**: User Story 3 is independently functional and verified.

---

## Phase 6: User Story 4 - Batch Resilience, Sequential Deduplication & Operational Observability (Priority: P2)

**Goal**: Ensure sequential intra-batch deduplication, skip items with `null`/blank `name` with `log.warn`, isolate Gene Ontology, MeSH, and per-item exceptions so remaining items always complete without rollback, and emit structured `@Slf4j` start/completion logs summarizing `received`, `created`, `updated`, `skipped`, and `failed`.

**Independent Test**: Submit mixed batches containing blank/null names, duplicate names within the same batch, ontology service exceptions (GO and MeSH independently), and single-item resolution exceptions; verify valid items persist and complete without duplicates or batch abortion.

### Implementation for User Story 4

- [X] T022 [US4] Add private `BatchMetrics` holder (`received`, `created`, `updated`, `skipped`, `failed`), structured `@Slf4j` start/completion summary logs, `null`/blank `name` skipping with `log.warn`, and independent `try/catch (Exception e)` isolation around `buildGeneOntologyTree`, `buildMeshOntologyTree`, and per-item processing in `src/main/java/com/biopatternsg/application/services/impl/PubtatorBiologicalObjectServiceImpl.java`

### Tests for User Story 4

- [X] T023 [P] [US4] Extend `PubtatorBiologicalObjectServiceImplTest` with tests for `null`/empty batches, blank/null item names skipped, intra-batch duplicate sequential handling, independent GO and MeSH ontology failure resilience, and per-item exception isolation in `src/test/java/com/biopatternsg/application/services/impl/PubtatorBiologicalObjectServiceImplTest.java`

**Checkpoint**: All 4 user stories are independently functional and resilient.

---

## Phase 7: Polish, Documentation Governance & Verification

**Purpose**: Mandatory project governance documentation updates and final compilation, ArchUnit, governance, and full regression test verification.

- [X] T024 [P] Create English use-case documentation (purpose, contracts, step-by-step flow, Mermaid `sequenceDiagram`, failure scenarios) in `.agents/use_cases/UpsertPubtatorBiologicalObjectsUseCase.md`
- [X] T025 [P] Index `UpsertPubtatorBiologicalObjectsUseCase.md` in `.agents/use_cases/README.md` and add `UpsertPubtatorBiologicalObjectsUseCase` to Section 5 of `.agents/architecture.md`
- [X] T026 [P] Add `POST /biological-object/pubtator` to the REST API Overview table in `README.md`
- [X] T027 Run `./mvnw clean compile` and `./mvnw test -Dtest=ArchitectureLayerTest,DocumentationGovernanceTest` to verify zero architectural or documentation governance violations
- [X] T028 Run the full regression test suite via `./mvnw test` and validate all criteria in `specs/009-upsert-pubtator-objects/quickstart.md`

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: No dependencies — starts immediately.
- **Foundational (Phase 2)**: Depends on Setup (`T001`) — BLOCKS all user stories.
- **User Story 1 (Phase 3 — P1 MVP)**: Depends on Foundational (`T002`–`T007`).
- **User Story 2 (Phase 4 — P1)**: Depends on `T013` (extends `PubtatorBiologicalObjectServiceImpl`).
- **User Story 3 (Phase 5 — P2)**: Depends on Foundational (`T002`, `T006`); can run in parallel with US1/US2 except `BiologicalObjectDtoMapper.java` (`T010` before `T019`).
- **User Story 4 (Phase 6 — P2)**: Depends on `T017` (adds metrics & fault-isolation wrappers around full `PubtatorBiologicalObjectServiceImpl` flow).
- **Polish & Governance (Phase 7)**: Documentation tasks (`T024`–`T026`) can run in parallel once `UpsertPubtatorBiologicalObjectsUseCase` (`T012`) exists; `T027`–`T028` run last after all code & docs are complete.

### Parallel Opportunities

- **Phase 2**: `T002`, `T003`, `T004`, `T005`, `T006` touch separate files and can run in parallel (`T007` follows `T005`/`T006`).
- **Phase 3 (US1)**: `T008`, `T009`, `T011` can run in parallel; `T016` tests across 4 separate test files can be written in parallel.
- **Phase 5 (US3)**: `T020` and `T021` can run in parallel after `T019`.
- **Phase 7**: `T024`, `T025`, `T026` touch separate Markdown files and can run in parallel before `T027` and `T028`.

---

## Parallel Example: Foundational Phase (Phase 2)

```bash
# Execute independent domain, port, and MongoDB collection/mapper edits in parallel:
Task: "T002 Add biotypes + addBiotypes(...) in BiologicalObject.java"
Task: "T003 Create PubtatorBiologicalObject record in domain/models/PubtatorBiologicalObject.java"
Task: "T004 Create UpsertPubtatorBiologicalObjects port in domain/port/in/UpsertPubtatorBiologicalObjects.java"
Task: "T005 Add findBySynonymIgnoreCase in BiologicalObjectRepository.java"
Task: "T006 Add biotypes to BiologicalObjectCollection.java and BiologicalObjectMapper.java"
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Complete Phase 1 (Setup) + Phase 2 (Foundational).
2. Complete Phase 3 (User Story 1: `POST /biological-object/pubtator`, async dispatcher, local case-insensitive synonym deduplication).
3. Validate User Story 1 independently with `T016`.

### Incremental Delivery

1. Phase 1 + Phase 2 → Domain, ports, and MongoDB foundation ready.
2. Phase 3 (US1) → Asynchronous batch endpoint + local deduplication (MVP).
3. Phase 4 (US2) → External resolution fallback + duplicate-prevention guard + GO/MeSH ontology builds.
4. Phase 5 (US3) → `biotypes` exposed in `BiologicalObjectDetailDTO` + full domain/mapper test coverage.
5. Phase 6 (US4) → Batch metrics logging, blank-item skipping, and independent fault isolation.
6. Phase 7 → Mandatory English use-case docs, `README.md`, ArchUnit + `DocumentationGovernanceTest`, and full `./mvnw test`.
