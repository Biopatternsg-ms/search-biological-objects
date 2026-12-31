---

description: "Actionable, dependency-ordered task list for renaming PubMed integration to Knowledge Base Service"
---

# Tasks: Rename PubMed Integration to Knowledge Base Service

**Input**: Design documents from `/specs/012-rename-knowledge-base-service/`

**Prerequisites**: `plan.md` (required), `spec.md` (required for user stories), `research.md`, `data-model.md`, `contracts/knowledge-base-client-contract.md`, `quickstart.md`

**Tests**: Unit test tasks are included because `spec.md` (FR-004, SC-003) and `plan.md` explicitly require unit test coverage for the renamed adapter, wrapper, and MicroProfile REST Client annotations.

**Organization**: Tasks are grouped by user story to enable independent implementation and testing of each story.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (e.g., `US1`, `US2`, `US3`)
- Include exact file paths in descriptions

## Path Conventions

- Single Quarkus Hexagonal project at repository root: `src/main/java/com/biopatternsg/`, `src/main/resources/`, `src/test/java/`

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Establish baseline verification before modifying integration files

- [X] T001 Audit existing `pubmed` references across `src/`, `README.md`, and `.agents/` and confirm baseline build/tests pass using JDK 21 in `pom.xml`

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Create the pure domain outbound port contract that all infrastructure integration layers implement

**⚠️ CRITICAL**: No user story implementation can complete before the renamed domain outbound port exists

- [X] T002 Create pure domain outbound port `KnowledgeBaseServiceRepository` declaring `PaginatedResult<PipelineSynonym> getSynonyms(String pipelineId, int page, int size)` (zero framework imports) in `src/main/java/com/biopatternsg/domain/port/out/external_repositories/KnowledgeBaseServiceRepository.java`

**Checkpoint**: Domain port contract ready — user story implementation can now proceed

---

## Phase 3: User Story 1 - Retrieve Pipeline Synonyms from the Renamed Knowledge Base Service (Priority: P1) 🎯 MVP

**Goal**: Connect `search-biological-objects` to `knowledge-base-service` via `KNOWLEDGE_BASE_SERVICE_URL` (default `http://knowledge-base-service:8080`) and `GET /knowledge-base/synonyms/{pipelineId}` with full unit test coverage

**Independent Test**: Run `QueryKnowledgeBaseServiceImplTest` and `KnowledgeBaseServiceAdapterTest` to verify `@RegisterRestClient(configKey = "knowledge-base-service-api")`, `@GET @Path("/knowledge-base/synonyms/{pipelineId}")`, wrapper delegation, and null-safe pagination mapping; inspect `src/main/resources/application.properties` for `knowledge-base-service-api/mp-rest/url`

### Implementation for User Story 1

- [X] T003 [P] [US1] Replace `pubmed-integration-api/mp-rest/url=${PUBMED-INTEGRATION:http://pubmed-integration:8080}` with `knowledge-base-service-api/mp-rest/url=${KNOWLEDGE_BASE_SERVICE_URL:http://knowledge-base-service:8080}` (keeping `pubtator-objects-in` RabbitMQ settings untouched) in `src/main/resources/application.properties`
- [X] T004 [P] [US1] Create `KnowledgeBaseServiceHttpClient` annotated with `@RegisterRestClient(configKey = "knowledge-base-service-api")` and `@GET @Path("/knowledge-base/synonyms/{pipelineId}")` accepting `@PathParam("pipelineId") String pipelineId`, `@QueryParam("page") int page`, `@QueryParam("size") int size` in `src/main/java/com/biopatternsg/infrastructure/clients/internal_clients/KnowledgeBaseServiceHttpClient.java`
- [X] T005 [P] [US1] Create `QueryKnowledgeBaseService` internal service interface declaring `PaginatedResultDTO<PipelineSynonymDTO> getSynonyms(String pipelineId, int page, int size)` in `src/main/java/com/biopatternsg/infrastructure/internal_services/QueryKnowledgeBaseService.java`
- [X] T006 [US1] Implement `QueryKnowledgeBaseServiceImpl` (`@ApplicationScoped`, `@Retry`, constructor-injected `@RestClient KnowledgeBaseServiceHttpClient`) delegating `getSynonyms` in `src/main/java/com/biopatternsg/infrastructure/internal_services/impl/QueryKnowledgeBaseServiceImpl.java`
- [X] T007 [US1] Implement `KnowledgeBaseServiceAdapter` (`@ApplicationScoped`, `@RequiredArgsConstructor`, implementing `KnowledgeBaseServiceRepository`) mapping `PaginatedResultDTO<PipelineSynonymDTO>` to `PaginatedResult<PipelineSynonym>` with null safety (`List.of()` when null) and single-expression method reference helper in `src/main/java/com/biopatternsg/infrastructure/adapters/out/external_repositories/KnowledgeBaseServiceAdapter.java`

### Tests for User Story 1

- [X] T008 [P] [US1] Create unit test `QueryKnowledgeBaseServiceImplTest` validating delegation to `KnowledgeBaseServiceHttpClient` and verifying `@RegisterRestClient(configKey = "knowledge-base-service-api")` and `@GET @Path("/knowledge-base/synonyms/{pipelineId}")` annotations in `src/test/java/com/biopatternsg/infrastructure/internal_services/impl/QueryKnowledgeBaseServiceImplTest.java`
- [X] T009 [P] [US1] Create unit test `KnowledgeBaseServiceAdapterTest` validating paginated DTO-to-domain mapping, empty/null `PaginatedResultDTO` and `items` handling, and delegation to `QueryKnowledgeBaseService` in `src/test/java/com/biopatternsg/infrastructure/adapters/out/external_repositories/KnowledgeBaseServiceAdapterTest.java`

**Checkpoint**: User Story 1 is fully implemented and independently testable via `QueryKnowledgeBaseServiceImplTest` and `KnowledgeBaseServiceAdapterTest`

---

## Phase 4: User Story 2 - Consistent Knowledge Base Naming Across Service Boundaries (Priority: P2)

**Goal**: Remove all obsolete `PubmedIntegration*` and `QueryPubmedIntegration*` types so zero stale internal-service identifiers remain in `src/main/` or `src/test/` while preserving HGNC's external `pubmed_id` field

**Independent Test**: Run grep audit across `src/` confirming zero obsolete `PubmedIntegration` / `QueryPubmedIntegration` / `pubmed-integration` references while `Docs.java` retains `@JsonProperty("pubmed_id")`, and verify `ArchitectureLayerTest` passes

### Implementation for User Story 2

- [X] T010 [P] [US2] Delete obsolete REST client `src/main/java/com/biopatternsg/infrastructure/clients/internal_clients/PubmedIntegrationHttpClient.java`
- [X] T011 [P] [US2] Delete obsolete internal service interface `src/main/java/com/biopatternsg/infrastructure/internal_services/QueryPubmedIntegration.java` and implementation `src/main/java/com/biopatternsg/infrastructure/internal_services/impl/QueryPubmedIntegrationImpl.java`
- [X] T012 [P] [US2] Delete obsolete outbound port `src/main/java/com/biopatternsg/domain/port/out/external_repositories/PubmedIntegrationRepository.java` and adapter `src/main/java/com/biopatternsg/infrastructure/adapters/out/external_repositories/PubmedIntegrationAdapter.java`
- [X] T013 [US2] Verify zero obsolete `PubmedIntegration` / `QueryPubmedIntegration` / `pubmed-integration` / `PUBMED-INTEGRATION` references remain in `src/main/` and `src/test/` while confirming `src/main/java/com/biopatternsg/infrastructure/external_services/dtos/hgnc/fetch/Docs.java` preserves `@JsonProperty("pubmed_id")`

**Checkpoint**: User Story 1 and User Story 2 are complete — codebase is clean with zero obsolete `PubmedIntegration*` types

---

## Phase 5: User Story 3 - Synchronized Operational & Architectural Documentation (Priority: P3)

**Goal**: Synchronize `README.md` and `.agents/` documentation with `knowledge-base-service` and `KNOWLEDGE_BASE_SERVICE_URL`

**Independent Test**: Run grep audit across `README.md` and `.agents/` confirming zero stale `pubmed-integration` / `PUBMED-INTEGRATION` / `PubmedIntegration*` references and execute `DocumentationGovernanceTest`

### Implementation for User Story 3

- [X] T014 [P] [US3] Update service overview, prerequisites, environment variable table (`KNOWLEDGE_BASE_SERVICE_URL`, default `http://knowledge-base-service:8080`), and Docker run example in `README.md`
- [X] T015 [P] [US3] Update service purpose, hexagonal diagram, package tree, internal integration section, and PubTator consumer publisher note (`pubmed-integration` → `knowledge-base-service`, `PubmedIntegrationAdapter` → `KnowledgeBaseServiceAdapter`, `PubmedIntegration` → `KnowledgeBaseService`) in `.agents/architecture.md`
- [X] T016 [P] [US3] Update internal microservice reference (`pubmed-integration` → `knowledge-base-service`) in `.agents/architecture-rules.md`
- [X] T017 [P] [US3] Update outbound port, sequence diagram participant, and failure scenario references (`PubmedIntegrationRepository` → `KnowledgeBaseServiceRepository`, `pubmed-integration` → `knowledge-base-service`) strictly in English in `.agents/use_cases/LaunchPipelineUseCase.md`

**Checkpoint**: All user stories (P1, P2, P3) are independently complete and synchronized

---

## Phase 6: Polish & Cross-Cutting Concerns

**Purpose**: End-to-end validation of quickstart scenarios, compilation, unit tests, and architectural/documentation gates

- [X] T018 Execute all verification checks in `specs/012-rename-knowledge-base-service/quickstart.md` confirming zero stale `pubmed-integration` references in `src/`, `README.md`, and `.agents/` and confirming RabbitMQ PubTator configuration and `BiologicalObjectController` routes are untouched
- [X] T019 Run `JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./mvnw clean compile` and `JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./mvnw test -o` verifying `ArchitectureLayerTest`, `DocumentationGovernanceTest`, and all unit tests pass with 0 failures and 0 errors

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: No dependencies — starts immediately (`T001`)
- **Foundational (Phase 2)**: Depends on Setup (`T002`) — blocks `KnowledgeBaseServiceAdapter` (`T007`)
- **User Story 1 (Phase 3)**: Depends on Phase 2; `T003`, `T004`, `T005` run in parallel → `T006` depends on `T004`/`T005` → `T007` depends on `T002`/`T005` → `T008`/`T009` run in parallel after `T006`/`T007`
- **User Story 2 (Phase 4)**: Depends on Phase 3 so replacement types exist before deleting legacy types; `T010`, `T011`, `T012` run in parallel → `T013` verifies cleanup
- **User Story 3 (Phase 5)**: Independent of Phase 3/4 code edits; `T014`, `T015`, `T016`, `T017` all run in parallel
- **Polish (Phase 6)**: Depends on Phases 3, 4, and 5 (`T018`, `T019`)

### Parallel Opportunities

```bash
# Phase 3 (User Story 1) parallel batch 1:
Task: "T003 Update application.properties"
Task: "T004 Create KnowledgeBaseServiceHttpClient.java"
Task: "T005 Create QueryKnowledgeBaseService.java"

# Phase 3 (User Story 1) parallel batch 2 (after T006/T007):
Task: "T008 Create QueryKnowledgeBaseServiceImplTest.java"
Task: "T009 Create KnowledgeBaseServiceAdapterTest.java"

# Phase 4 (User Story 2) parallel deletions:
Task: "T010 Delete PubmedIntegrationHttpClient.java"
Task: "T011 Delete QueryPubmedIntegration.java and QueryPubmedIntegrationImpl.java"
Task: "T012 Delete PubmedIntegrationRepository.java and PubmedIntegrationAdapter.java"

# Phase 5 (User Story 3) parallel documentation updates:
Task: "T014 Update README.md"
Task: "T015 Update .agents/architecture.md"
Task: "T016 Update .agents/architecture-rules.md"
Task: "T017 Update .agents/use_cases/LaunchPipelineUseCase.md"
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)
1. Complete Phase 1 (`T001`) + Phase 2 (`T002`).
2. Complete Phase 3 (`T003`–`T009`) to establish the working `knowledge-base-service` integration and unit tests.
3. Validate User Story 1 independently before cleanup.

### Incremental Delivery
1. Setup + Foundational (`T001`–`T002`) → Outbound port contract ready.
2. User Story 1 (`T003`–`T009`) → Working `knowledge-base-service` integration + unit tests (MVP).
3. User Story 2 (`T010`–`T013`) → Legacy `PubmedIntegration*` removal and zero-reference verification.
4. User Story 3 (`T014`–`T017`) → Synchronized `README.md` and `.agents/` documentation.
5. Polish (`T018`–`T019`) → Full compile, `ArchitectureLayerTest`, `DocumentationGovernanceTest`, and full unit test suite.
