# Tasks: Biological Object Resolution Refactoring (Chain of Responsibility & `local_*` Naming)

**Input**: Design documents from `/specs/007-biological-object-chain-refactoring/`  
**Prerequisites**: [plan.md](plan.md), [spec.md](spec.md), [research.md](research.md), [data-model.md](data-model.md), [contracts/biological-object-search-service.md](contracts/biological-object-search-service.md), [quickstart.md](quickstart.md)

**Tests**: Unit tests are explicitly required by `spec.md` (FR-011, User Story 4) and `quickstart.md`, and are included in Phase 6 alongside documentation synchronization and Phase 7 verification gates.

**Organization**: Tasks are grouped by user story to enable independent implementation and verification of each increment.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies on incomplete tasks)
- **[Story]**: Which user story this task belongs to (`[US1]`, `[US2]`, `[US3]`, `[US4]`)
- Exact repository-relative file paths are included in every task description.

---

## Phase 1: Setup (Baseline Verification)

**Purpose**: Confirm the workspace compiles and passes existing tests before modifying the resolution package.

- [X] T001 Verify clean baseline build and existing test suite pass via `./mvnw clean test` in `services/search-biological-objects`

---

## Phase 2: Foundational (Core Stateless Chain Contracts)

**Purpose**: Establish the stateless Chain of Responsibility contracts and refactored lookup enum required by all user stories.

**⚠️ CRITICAL**: No user story implementation can begin until this phase is complete.

- [X] T002 [P] Create package-private `BiologicalObjectSearchScope` enum with constants `ALL` and `LOCAL_ONLY` in `src/main/java/com/biopatternsg/application/services/impl/biological_object_strategy/BiologicalObjectSearchScope.java`
- [X] T003 [P] Create package-private `BiologicalObjectChainHandler` interface declaring `int order()`, `boolean supports(BiologicalObjectSearchScope scope)`, and `Optional<BiologicalObject> handle(BiologicalObjectConfig config)` in `src/main/java/com/biopatternsg/application/services/impl/biological_object_strategy/BiologicalObjectChainHandler.java`
- [X] T004 [P] Refactor `BiologicalObjectEnum` to rename `USER_UNIPROT_ID("user_uniprot")`, `USER_HGNC_ID("user_hgnc")`, `USER_SYMBOL("user_symbol")` to `LOCAL_UNIPROT_ID("local_uniprot")`, `LOCAL_HGNC_ID("local_hgnc")`, `LOCAL_SYMBOL("local_symbol")`, retain `UNIPROT_ID("uniprot")`, `HGNC_ID("hgnc")`, `SYMBOL("symbol")`, rename loop variable `headerEnum` to `entry`, and return `Optional<BiologicalObjectEnum>` from `getValue(String value)` in `src/main/java/com/biopatternsg/application/services/impl/biological_object_strategy/BiologicalObjectEnum.java`

**Checkpoint**: Stateless chain contract, scope enum, and `local_*` lookup enum are ready.

---

## Phase 3: User Story 1 - Unified Stateless Chain for Biological Object Resolution (Priority: P1) 🎯 MVP

**Goal**: Replace the overlapping Strategy + mutable `ChainResponsibility` wiring with stateless `BiologicalObjectByLocal*` handlers and a unified `@All List<BiologicalObjectChainHandler>` orchestrator in `BiologicalObjectSearch`.

**Independent Test**: Invoke `BiologicalObjectSearch#request(BiologicalObjectConfig)` with local and external matches, missing matches, and `null` config; verify deterministic priority order (`10` → `20` → `30` → `40` → `50` → `60`), centralized symbol-only fallback, and `ApiException(400)` on `null` config with zero mutable `next` fields.

### Implementation for User Story 1

- [X] T005 [P] [US1] Create `@ApplicationScoped` `BiologicalObjectByLocalUniprotId` implementing `BiologicalObjectChainHandler` (`order() = 10`, supports `ALL` and `LOCAL_ONLY`, guards `config.getUniprotId() == null || config.getUniprotId().isBlank()`, delegates to `BiologicalObjectRepository#findByUniprotId`) in `src/main/java/com/biopatternsg/application/services/impl/biological_object_strategy/BiologicalObjectByLocalUniprotId.java`
- [X] T006 [P] [US1] Create `@ApplicationScoped` `BiologicalObjectByLocalHgncId` implementing `BiologicalObjectChainHandler` (`order() = 20`, supports `ALL` and `LOCAL_ONLY`, guards `config.getHgncId() == null || config.getHgncId().isBlank()`, delegates to `BiologicalObjectRepository#findByHgncId`) in `src/main/java/com/biopatternsg/application/services/impl/biological_object_strategy/BiologicalObjectByLocalHgncId.java`
- [X] T007 [P] [US1] Create `@ApplicationScoped` `BiologicalObjectByLocalSymbol` implementing `BiologicalObjectChainHandler` (`order() = 30`, supports `ALL` and `LOCAL_ONLY`, guards `config.getSymbol() == null || config.getSymbol().isBlank()`, delegates to `BiologicalObjectRepository#findBySymbol`) in `src/main/java/com/biopatternsg/application/services/impl/biological_object_strategy/BiologicalObjectByLocalSymbol.java`
- [X] T008 [US1] Refactor `BiologicalObjectSearch` to implement only `BiologicalObjectSearchService`, accept `@All List<BiologicalObjectChainHandler>` in a 1-parameter constructor sorted once by `Comparator.comparingInt(BiologicalObjectChainHandler::order)` into an immutable list, and implement `request(BiologicalObjectConfig)` validating `config == null` (throwing `ApiException(GeneralError.BAD_REQUEST, 400, "Biological object config must not be null")`), executing with `BiologicalObjectSearchScope.ALL`, and centrally returning `BiologicalObject.builder().symbol(config.getSymbol()).build()` on miss in `src/main/java/com/biopatternsg/application/services/impl/biological_object_strategy/BiologicalObjectSearch.java`
- [X] T009 [P] [US1] Delete obsolete Strategy, mutable Chain, and `user_*` files (`BuildBiologicalObjectStrategy.java`, `BiologicalObjectContext.java`, `ChainResponsibility.java`, `BiologicalObjectByUserUniprotId.java`, `BiologicalObjectByUserHgncId.java`, `BiologicalObjectByUserSymbol.java`) in `src/main/java/com/biopatternsg/application/services/impl/biological_object_strategy/`

**Checkpoint**: User Story 1 core stateless chain and local handlers are in place (note: external handlers are migrated to `BiologicalObjectChainHandler` in US3 before final compilation).

---

## Phase 4: User Story 2 - Local-Only Lookup by Type & Value with `local_*` Naming (Priority: P1)

**Goal**: Support `findByTypeAndValue(String type, String value)` using `BiologicalObjectEnum` (`local_uniprot`, `local_hgnc`, `local_symbol`, `uniprot`, `hgnc`, `symbol`) strictly in `LOCAL_ONLY` scope with zero external API calls and `null` on miss.

**Independent Test**: Invoke `BiologicalObjectSearch#findByTypeAndValue(type, value)` for all 6 valid types (hits and misses) and invalid/`null`/legacy `user_*` types; verify only local handlers run, misses return `null` without fallback, and invalid types throw `ApiException(400)`.

### Implementation for User Story 2

- [X] T010 [US2] Implement `findByTypeAndValue(String type, String value)` and private config-mapping helper in `src/main/java/com/biopatternsg/application/services/impl/biological_object_strategy/BiologicalObjectSearch.java` validating `type` via `BiologicalObjectEnum.getValue(type)` (throwing `ApiException(GeneralError.BAD_REQUEST, 400, ...)` when `type == null` or unsupported), mapping `LOCAL_UNIPROT_ID`/`UNIPROT_ID` → `uniprotId`, `LOCAL_HGNC_ID`/`HGNC_ID` → `hgncId`, `LOCAL_SYMBOL`/`SYMBOL` → `symbol`, executing strictly with `BiologicalObjectSearchScope.LOCAL_ONLY`, and returning `null` when absent without triggering the symbol-only fallback

**Checkpoint**: User Stories 1 and 2 are both implemented in `BiologicalObjectSearch`.

---

## Phase 5: User Story 3 - Consistent External Enrichment & Null-Safe Error Handling (Priority: P2)

**Goal**: Consolidate duplicated HGNC/UniProt/GO enrichment into `ExternalBiologicalObjectEnricher`, migrate all 3 external handlers to `BiologicalObjectChainHandler`, fix `hgncResponse == null` NPEs and missing `geneFamilies` on UniProt lookup, and enforce null/blank guards and `@Slf4j` logging across all external handlers.

**Independent Test**: Exercise external handlers and `ExternalBiologicalObjectEnricher` with missing HGNC/UniProt responses, populated HGNC `geneFamilies` on UniProt lookups, blank identifiers, and repository exceptions; verify zero `NullPointerException`, populated `geneFamilies`, and logged mid-chain resilience.

### Implementation for User Story 3

- [X] T011 [US3] Create package-private `@ApplicationScoped` `ExternalBiologicalObjectEnricher` with constructor-injected `HGNCRepository` and `UniprotRepository`, providing `buildFromHgnc(HGNCResponse)` (guarding `uniprotId == null || uniprotId.isBlank()` and `uniprotResponse == null`), `buildFromUniprot(UniprotResponse, String)` (populating `biologicalObject.setGeneFamilies(hgncResponse.getGeneFamilies())` when `hgncResponse != null`), and shared private `buildGeneOntology(UniprotResponse)` in `src/main/java/com/biopatternsg/application/services/impl/biological_object_strategy/ExternalBiologicalObjectEnricher.java`
- [X] T012 [P] [US3] Refactor `BiologicalObjectByUniprotId` to implement `BiologicalObjectChainHandler` (`order() = 40`, `supports(scope)` returns `scope == BiologicalObjectSearchScope.ALL`), remove `BuildBiologicalObjectStrategy`, `ChainResponsibility`, and mutable `next`/`setNext`/`getNext`, guard `config.getUniprotId() == null || config.getUniprotId().isBlank()` and `uniprotResponse == null`, delegate to `ExternalBiologicalObjectEnricher#buildFromUniprot`, and log exceptions via `@Slf4j` in `src/main/java/com/biopatternsg/application/services/impl/biological_object_strategy/BiologicalObjectByUniprotId.java`
- [X] T013 [P] [US3] Refactor `BiologicalObjectByHgncId` to implement `BiologicalObjectChainHandler` (`order() = 50`, `supports(scope)` returns `scope == BiologicalObjectSearchScope.ALL`), remove `BuildBiologicalObjectStrategy`, `ChainResponsibility`, and mutable `next`/`setNext`/`getNext`, guard `config.getHgncId() == null || config.getHgncId().isBlank()` and `hgncResponse == null`, delegate to `ExternalBiologicalObjectEnricher#buildFromHgnc`, and log exceptions via `@Slf4j` in `src/main/java/com/biopatternsg/application/services/impl/biological_object_strategy/BiologicalObjectByHgncId.java`
- [X] T014 [P] [US3] Refactor `BiologicalObjectBySymbol` to implement `BiologicalObjectChainHandler` (`order() = 60`, `supports(scope)` returns `scope == BiologicalObjectSearchScope.ALL`), remove `BuildBiologicalObjectStrategy`, `ChainResponsibility`, mutable `next`/`setNext`/`getNext`, and embedded fallback construction, guard `config.getSymbol() == null || config.getSymbol().isBlank()` and `hgncResponse == null`, delegate to `ExternalBiologicalObjectEnricher#buildFromHgnc`, and add `@Slf4j` exception logging in `src/main/java/com/biopatternsg/application/services/impl/biological_object_strategy/BiologicalObjectBySymbol.java`

**Checkpoint**: All 6 handlers and `BiologicalObjectSearch` compile cleanly as a unified, stateless, null-safe Chain of Responsibility.

---

## Phase 6: User Story 4 - Automated Test Coverage & Synchronized Architecture Documentation (Priority: P3)

**Goal**: Achieve full unit test coverage for `biological_object_strategy` and synchronize `.agents/use_cases/FindBiologicalObjectUseCase.md` and `.agents/architecture.md` with the refactored design.

**Independent Test**: Run unit tests under `com.biopatternsg.application.services.impl.biological_object_strategy.*Test` and `DocumentationGovernanceTest`; verify 100% pass rate with zero governance violations.

### Tests & Documentation for User Story 4

- [X] T015 [P] [US4] Create `BiologicalObjectSearchTest` covering `request(config)` priority order (`LocalUniprot` → `LocalHgnc` → `LocalSymbol` → `ExternalUniprot` → `ExternalHgnc` → `ExternalSymbol` → symbol fallback), `null` config `ApiException(400)`, `findByTypeAndValue` for all 6 valid types (`local_uniprot`, `local_hgnc`, `local_symbol`, `uniprot`, `hgnc`, `symbol`) verifying `LOCAL_ONLY` isolation (zero external calls, `null` on miss), and `ApiException(400)` for `null`, blank, unsupported, or legacy `user_*` types in `src/test/java/com/biopatternsg/application/services/impl/biological_object_strategy/BiologicalObjectSearchTest.java`
- [X] T016 [P] [US4] Create `ExternalBiologicalObjectEnricherTest` covering `buildFromHgnc` (with UniProt enrichment, blank `uniprotId`, and null UniProt response) and `buildFromUniprot` (verifying `geneFamilies` enrichment when HGNC metadata is present and graceful handling when HGNC returns `null`) in `src/test/java/com/biopatternsg/application/services/impl/biological_object_strategy/ExternalBiologicalObjectEnricherTest.java`
- [X] T017 [P] [US4] Create `BiologicalObjectHandlersTest` covering all 6 handlers' `order()`, `supports(scope)`, null/blank identifier guards, `null` repository response handling without `NullPointerException`, and mid-chain exception resilience when external repositories throw runtime exceptions in `src/test/java/com/biopatternsg/application/services/impl/biological_object_strategy/BiologicalObjectHandlersTest.java`
- [X] T018 [P] [US4] Update `.agents/use_cases/FindBiologicalObjectUseCase.md` (English) to remove `BiologicalObjectContext` and Strategy references, document `BiologicalObjectSearchService#findByTypeAndValue` executing the unified Chain of Responsibility in `LOCAL_ONLY` scope with `local_uniprot`/`local_hgnc`/`local_symbol` and `uniprot`/`hgnc`/`symbol` types, and update the Mermaid `sequenceDiagram` block
- [X] T019 [P] [US4] Update `.agents/architecture.md` (Spanish, Sections 1, 3, and 5) to reflect global local persistence (`local_*`), the unified stateless Chain of Responsibility in `biological_object_strategy`, and `FindBiologicalObjectUseCase` local-only behavior

**Checkpoint**: Unit tests and documentation are complete and synchronized.

---

## Phase 7: Polish & Cross-Cutting Verification

**Purpose**: Execute all quality gates and quickstart validation steps.

- [X] T020 Run `./mvnw clean compile` and `./mvnw test -Dtest="com.biopatternsg.application.services.impl.biological_object_strategy.*Test"` to confirm clean compilation and 100% pass rate for all new unit tests
- [X] T021 Run `./mvnw test -Dtest=ArchitectureLayerTest,DocumentationGovernanceTest` and full `./mvnw test` per `specs/007-biological-object-chain-refactoring/quickstart.md` to confirm zero architectural, documentation, or regression violations

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: Starts immediately (`T001`).
- **Foundational (Phase 2)**: Depends on Setup (`T002`, `T003`, `T004` can run in parallel) — BLOCKS all user stories.
- **User Story 1 (Phase 3)**: Depends on Phase 2. `T005`, `T006`, `T007`, `T009` can run in parallel; `T008` depends on `T002`, `T003`.
- **User Story 2 (Phase 4)**: Depends on `T004` and `T008` (`T010` updates `BiologicalObjectSearch.java`).
- **User Story 3 (Phase 5)**: Depends on Phase 2. `T011` must complete before `T012`, `T013`, `T014` (which then run in parallel).
- **User Story 4 (Phase 6)**: Depends on Phases 3–5 for unit tests (`T015`, `T016`, `T017` run in parallel); documentation tasks (`T018`, `T019`) can also run in parallel.
- **Polish (Phase 7)**: Depends on Phases 3–6 (`T020` then `T021`).

### Parallel Opportunities

- **Phase 2**: `T002`, `T003`, `T004` touch distinct files and run concurrently.
- **Phase 3 (US1)**: `T005`, `T006`, `T007`, and `T009` touch distinct files and run concurrently.
- **Phase 5 (US3)**: After `T011`, `T012`, `T013`, and `T014` touch distinct handler classes and run concurrently.
- **Phase 6 (US4)**: All 5 tasks (`T015`, `T016`, `T017`, `T018`, `T019`) touch distinct test/doc files and run concurrently.

### Parallel Example: User Story 3

```bash
# First create the shared enricher:
Task: T011 Create ExternalBiologicalObjectEnricher.java

# Then refactor all 3 external handlers in parallel:
Task: T012 Refactor BiologicalObjectByUniprotId.java
Task: T013 Refactor BiologicalObjectByHgncId.java
Task: T014 Refactor BiologicalObjectBySymbol.java
```

### Parallel Example: User Story 4

```bash
# Run all unit test and documentation tasks in parallel:
Task: T015 Create BiologicalObjectSearchTest.java
Task: T016 Create ExternalBiologicalObjectEnricherTest.java
Task: T017 Create BiologicalObjectHandlersTest.java
Task: T018 Update .agents/use_cases/FindBiologicalObjectUseCase.md
Task: T019 Update .agents/architecture.md
```

---

## Implementation Strategy

### MVP First (User Stories 1 & 2 + US3 Compilation Gate)

1. Complete **Phase 1 (Setup)** and **Phase 2 (Foundational)**.
2. Complete **Phase 3 (US1)**, **Phase 4 (US2)**, and **Phase 5 (US3)** so all 6 handlers implement `BiologicalObjectChainHandler` and obsolete `ChainResponsibility`/`BuildBiologicalObjectStrategy` types are completely removed.
3. Complete **Phase 6 (US4)** to lock in behavior with unit tests and synchronize `.agents/` docs.
4. Complete **Phase 7 (Polish)** to pass all Maven compile, unit test, ArchUnit, and documentation governance gates.
