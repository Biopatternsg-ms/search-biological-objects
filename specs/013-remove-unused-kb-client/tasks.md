---

description: "Actionable, dependency-ordered task list for removing unused knowledge-base-service outbound client and dead synonym flow"
---

# Tasks: Remove Unused Knowledge Base Service Outbound Client

**Input**: Design documents from `/specs/013-remove-unused-kb-client/`

**Prerequisites**: `plan.md` (required), `spec.md` (required for user stories), `research.md`, `data-model.md`, `contracts/cleanup-scope-contract.md`, `quickstart.md`

**Tests**: No new test tasks are required; obsolete tests exclusively targeting deleted classes are removed in US1, and all remaining unit, ArchUnit, and documentation governance tests are verified in the Polish phase.

**Organization**: Tasks are grouped by user story to enable independent implementation and testing of each story.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (e.g., `US1`, `US2`, `US3`)
- Include exact file paths in descriptions

## Path Conventions

- Single Quarkus Hexagonal project at repository root: `src/main/java/com/biopatternsg/`, `src/main/resources/`, `src/test/java/`

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Verify baseline state before deleting unused integration files

- [X] T001 Confirm zero unexpected callers of `KnowledgeBaseServiceRepository`, `UnmatchedSynonymService`, `PipelineSynonym`, or `PipelineSynonymDTO` exist outside the scheduled deletion list in `src/main/` and `src/test/`

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: No foundational infrastructure changes are required before user story deletion tasks begin (no new entities, ports, or frameworks)

**Checkpoint**: Ready to proceed directly into user story phases

---

## Phase 3: User Story 1 - Eliminate Orphaned Knowledge Base Outbound Integration & Synonym Flow (Priority: P1) 🎯 MVP

**Goal**: Delete all 9 orphaned production source files and 2 exclusive unit test files belonging to the retired `knowledge-base-service` outbound HTTP client and `UnmatchedSynonymService`

**Independent Test**: Confirm all 11 files are deleted, zero references remain in `src/`, and `./mvnw clean test` compiles cleanly and passes all remaining unit and ArchUnit tests

### Implementation for User Story 1

- [X] T002 [P] [US1] Delete orphaned outbound port `src/main/java/com/biopatternsg/domain/port/out/external_repositories/KnowledgeBaseServiceRepository.java` and adapter `src/main/java/com/biopatternsg/infrastructure/adapters/out/external_repositories/KnowledgeBaseServiceAdapter.java`
- [X] T003 [P] [US1] Delete orphaned internal service wrapper `src/main/java/com/biopatternsg/infrastructure/internal_services/QueryKnowledgeBaseService.java`, implementation `src/main/java/com/biopatternsg/infrastructure/internal_services/impl/QueryKnowledgeBaseServiceImpl.java`, and REST client `src/main/java/com/biopatternsg/infrastructure/clients/internal_clients/KnowledgeBaseServiceHttpClient.java`
- [X] T004 [P] [US1] Delete orphaned synonym models `src/main/java/com/biopatternsg/domain/models/PipelineSynonym.java` and `src/main/java/com/biopatternsg/infrastructure/dtos/PipelineSynonymDTO.java`
- [X] T005 [P] [US1] Delete orphaned unmatched synonym service `src/main/java/com/biopatternsg/application/services/UnmatchedSynonymService.java` and implementation `src/main/java/com/biopatternsg/application/services/impl/UnmatchedSynonymServiceImpl.java`
- [X] T006 [P] [US1] Delete exclusive unit tests `src/test/java/com/biopatternsg/infrastructure/adapters/out/external_repositories/KnowledgeBaseServiceAdapterTest.java` and `src/test/java/com/biopatternsg/infrastructure/internal_services/impl/QueryKnowledgeBaseServiceImplTest.java`

**Checkpoint**: User Story 1 complete — all orphaned production and test code removed

---

## Phase 4: User Story 2 - Remove Unnecessary Runtime Configuration Surface (Priority: P2)

**Goal**: Remove the stale `knowledge-base-service-api/mp-rest/url` (`KNOWLEDGE_BASE_SERVICE_URL`) property while preserving active `config-and-control`, `ontologies`, and RabbitMQ `pubtator-objects-in` settings

**Independent Test**: Inspect `src/main/resources/application.properties` to confirm `knowledge-base-service-api` and `KNOWLEDGE_BASE_SERVICE_URL` are removed while `config-and-control-api`, `ontologies-api`, and `pubtator-objects-in` remain unchanged

### Implementation for User Story 2

- [X] T007 [US2] Remove `knowledge-base-service-api/mp-rest/url=${KNOWLEDGE_BASE_SERVICE_URL:http://knowledge-base-service:8080}` while keeping `config-and-control-api`, `ontologies-api`, external biological APIs, and `pubtator-objects-in` RabbitMQ properties intact in `src/main/resources/application.properties`

**Checkpoint**: User Story 2 complete — runtime configuration cleaned without impacting active integrations

---

## Phase 5: User Story 3 - Align Documentation with Actual Service Topology (Priority: P3)

**Goal**: Synchronize `README.md` and `.agents/` documentation to remove stale `KNOWLEDGE_BASE_SERVICE_URL`, outbound `knowledge-base-service` HTTP references, and `UnmatchedSynonymService` references while preserving the RabbitMQ PubTator consumer note

**Independent Test**: Run grep audit across `README.md` and `.agents/` and execute `DocumentationGovernanceTest`

### Implementation for User Story 3

- [X] T008 [P] [US3] Remove `KNOWLEDGE_BASE_SERVICE_URL` and outbound `knowledge-base-service` HTTP dependency references from overview, prerequisites, environment variable table, and Docker run example in `README.md`
- [X] T009 [P] [US3] Remove `KnowledgeBaseServiceAdapter`, `KnowledgeBaseService` wrapper, and `knowledge-base-service-api` outbound HTTP references from sections 1, 2, 3, and 7 while preserving the RabbitMQ `pubtator-objects-in` consumer note in `.agents/architecture.md`
- [X] T010 [P] [US3] Remove `UnmatchedSynonymService` (sections 2.2 and 3.1) and `knowledge-base-service` from the outbound MicroProfile REST Clients list (section 5.2) in `.agents/architecture-rules.md`
- [X] T011 [P] [US3] Remove stale `KnowledgeBaseServiceRepository`, `KnowledgeBase`, and `knowledge-base-service` references (strictly in English) in `.agents/use_cases/LaunchPipelineUseCase.md`

**Checkpoint**: All user stories (P1, P2, P3) are complete and synchronized

---

## Phase 6: Polish & Cross-Cutting Concerns

**Purpose**: End-to-end validation of cleanup, compilation, and governance gates

- [X] T012 Execute all verification checks in `specs/013-remove-unused-kb-client/quickstart.md` confirming zero references to removed classes or `KNOWLEDGE_BASE_SERVICE_URL` in `src/`, `README.md`, and `.agents/` and confirming RabbitMQ `pubtator-objects-in` settings remain intact
- [X] T013 Run `JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./mvnw clean compile` and `JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./mvnw test -o` verifying `ArchitectureLayerTest`, `DocumentationGovernanceTest`, PubTator consumer/service tests, and all remaining unit tests pass with 0 failures and 0 errors

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: Starts immediately (`T001`)
- **Foundational (Phase 2)**: None required
- **User Stories (Phases 3, 4, 5)**: Can run in parallel after `T001` since US1 deletes Java files, US2 edits `application.properties`, and US3 edits documentation files
- **Polish (Phase 6)**: Depends on Phases 3, 4, and 5 (`T012`, `T013`)

### Parallel Opportunities

```bash
# Phase 3 (US1) all file deletions in parallel:
Task: "T002 Delete KnowledgeBaseServiceRepository.java and KnowledgeBaseServiceAdapter.java"
Task: "T003 Delete QueryKnowledgeBaseService.java, QueryKnowledgeBaseServiceImpl.java, KnowledgeBaseServiceHttpClient.java"
Task: "T004 Delete PipelineSynonym.java and PipelineSynonymDTO.java"
Task: "T005 Delete UnmatchedSynonymService.java and UnmatchedSynonymServiceImpl.java"
Task: "T006 Delete KnowledgeBaseServiceAdapterTest.java and QueryKnowledgeBaseServiceImplTest.java"

# Phase 5 (US3) all documentation updates in parallel:
Task: "T008 Update README.md"
Task: "T009 Update .agents/architecture.md"
Task: "T010 Update .agents/architecture-rules.md"
Task: "T011 Update .agents/use_cases/LaunchPipelineUseCase.md"
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)
1. Complete `T001` and Phase 3 (`T002`–`T006`) to remove all dead production and test code.
2. Validate compilation and remaining tests.

### Incremental Delivery
1. US1 (`T002`–`T006`) → Dead code removed.
2. US2 (`T007`) → Stale `application.properties` entry removed.
3. US3 (`T008`–`T011`) → Operational and architectural documentation synchronized.
4. Polish (`T012`–`T013`) → Full grep audit, clean compile, and full test/governance suite.
