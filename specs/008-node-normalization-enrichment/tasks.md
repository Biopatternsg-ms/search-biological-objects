# Tasks: Biological Object Enrichment via SRI Node Normalization & Name Resolution

**Input**: Design documents from `/specs/008-node-normalization-enrichment/`  
**Prerequisites**: [plan.md](plan.md), [spec.md](spec.md), [research.md](research.md), [data-model.md](data-model.md), [contracts/sri-external-apis.md](contracts/sri-external-apis.md), [quickstart.md](quickstart.md)

**Tests**: Comprehensive unit tests are explicitly required by `spec.md` (FR-013, Acceptance Criteria) and `quickstart.md`, and are included in Phase 5 alongside documentation updates and Phase 6 verification gates.

**Organization**: Tasks are grouped by user story to enable independent implementation and verification of each increment.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies on incomplete tasks)
- **[Story]**: Which user story this task belongs to (`[US1]`, `[US2]`, `[US3]`)
- Exact repository-relative file paths are included in every task description.

---

## Phase 1: Setup (External API Configuration)

**Purpose**: Configure externalized MicroProfile REST Client base URLs with SRI defaults.

- [X] T001 Add `node-normalization-api/mp-rest/url=${NODE_NORMALIZATION_URL:https://nodenormalization-sri.renci.org}` and `name-resolution-api/mp-rest/url=${NAME_RESOLUTION_URL:https://name-resolution-sri.renci.org}` to `src/main/resources/application.properties`

---

## Phase 2: Foundational (Domain Models, Outbound Ports, Persistence & Delivery Mapping)

**Purpose**: Establish pure domain models, outbound ports, and end-to-end `identifiers` persistence and detail-DTO mapping required by all user stories.

**⚠️ CRITICAL**: No user story implementation can begin until this phase is complete.

- [X] T002 [P] Add `private List<String> identifiers;` and null-safe `addIdentifiers(Collection<String> newIdentifiers)` (filtering `null`/blank entries and preserving insertion order without duplicates) to `src/main/java/com/biopatternsg/domain/models/BiologicalObject.java`
- [X] T003 [P] Create pure domain `record` `NormalizedNodeResult(String canonicalId, String label, List<String> identifiers)` (zero framework imports) in `src/main/java/com/biopatternsg/domain/models/external_entities/NormalizedNodeResult.java`
- [X] T004 [P] Create pure domain `record` `NameResolutionResult(String curie, String label, Set<String> synonyms)` (zero framework imports) in `src/main/java/com/biopatternsg/domain/models/external_entities/NameResolutionResult.java`
- [X] T005 [P] Create domain outbound port `NodeNormalizationRepository` declaring `Optional<NormalizedNodeResult> findNormalizedNode(String curie)` in `src/main/java/com/biopatternsg/domain/port/out/external_repositories/NodeNormalizationRepository.java`
- [X] T006 [P] Create domain outbound port `NameResolutionRepository` declaring `Optional<NameResolutionResult> lookupBySymbol(String symbol)` in `src/main/java/com/biopatternsg/domain/port/out/external_repositories/NameResolutionRepository.java`
- [X] T007 [P] Add `private List<String> identifiers;` to `src/main/java/com/biopatternsg/infrastructure/mongo_db/collections/BiologicalObjectCollection.java`
- [X] T008 Map `identifiers` bidirectionally with null safety in `toBiologicalObject` and `toBiologicalObjectCollection` in `src/main/java/com/biopatternsg/infrastructure/mongo_db/mappers/BiologicalObjectMapper.java`
- [X] T009 [P] Add `List<String> identifiers` component to `BiologicalObjectDetailDTO` in `src/main/java/com/biopatternsg/infrastructure/adapters/dtos/BiologicalObjectDetailDTO.java` (leaving `BiologicalObjectDTO` unchanged)
- [X] T010 Map `model.getIdentifiers()` in `toDetailDto(BiologicalObject)` in `src/main/java/com/biopatternsg/infrastructure/adapters/mappers/BiologicalObjectDtoMapper.java`

**Checkpoint**: Domain ports/models and `identifiers` persistence/delivery plumbing are ready.

---

## Phase 3: User Story 1 - Cross-Database Equivalent Identifiers via Node Normalization (Priority: P1) 🎯 MVP

**Goal**: Integrate SRI Node Normalization (`node-normalization-api`) and enrich all standard external biological object lookups (Flow A: HGNC ID, UniProt ID, canonical Symbol) with deduplicated cross-database `identifiers` while degrading gracefully on misses or outages.

**Independent Test**: Resolve a biological object via HGNC ID, UniProt ID, or canonical Symbol with mocked `NodeNormalizationRepository`; verify `hgncId` is passed as-is, `uniprotId` is prefixed with `"UniProtKB:"`, `identifiers` are populated on `BiologicalObject`, and empty/error responses leave the object intact.

### Implementation for User Story 1

- [X] T011 [P] [US1] Create Jackson `record` DTOs `NormalizedNodeDTO` (with `@JsonProperty("id")` and `@JsonProperty("equivalent_identifiers")`), `NormalizedNodeIdDTO`, and `EquivalentIdentifierDTO` (all with `@JsonIgnoreProperties(ignoreUnknown = true)`) under `src/main/java/com/biopatternsg/infrastructure/clients/model/node_normalization/`
- [X] T012 [P] [US1] Create `NodeNormalizationHttpClient` (`@RegisterRestClient(configKey = "node-normalization-api")`, `GET /get_normalized_nodes?curie={curie}` returning `Map<String, NormalizedNodeDTO>`) in `src/main/java/com/biopatternsg/infrastructure/clients/external_clients/NodeNormalizationHttpClient.java`
- [X] T013 [P] [US1] Create stateless `public final` `NodeNormalizationMapper` with private constructor mapping `NormalizedNodeDTO` to `Optional<NormalizedNodeResult>` (filtering `null`/blank identifiers and deduplicating while preserving insertion order) in `src/main/java/com/biopatternsg/infrastructure/adapters/mappers/NodeNormalizationMapper.java`
- [X] T014 [US1] Create `@ApplicationScoped` `NodeNormalizationAdapter implements NodeNormalizationRepository` calling `NodeNormalizationHttpClient`, safely handling `null`/blank `curie`, `{"<curie>": null}` map entries, empty `equivalent_identifiers`, and catching/logging client exceptions (sanitizing `\r`/`\n` in log inputs) in `src/main/java/com/biopatternsg/infrastructure/adapters/out/external_repositories/NodeNormalizationAdapter.java`
- [X] T015 [US1] Update `ExternalBiologicalObjectEnricher` (3 constructor params: `HGNCRepository`, `UniprotRepository`, `NodeNormalizationRepository`) to enrich `buildFromHgnc` and `buildFromUniprot` with a single Node Normalization call (`hgncId` as-is if non-blank, else `"UniProtKB:" + uniprotId`) with graceful degradation, and expose single-pass non-recursive helpers `findNormalizedNode(String curie)` and `enrichFromDiscoveredIds(String hgncId, String uniprotId)` in `src/main/java/com/biopatternsg/application/services/impl/biological_object_strategy/ExternalBiologicalObjectEnricher.java`

**Checkpoint**: User Story 1 (Flow A — Node Normalization enrichment) is complete and independently verifiable.

---

## Phase 4: User Story 2 - Semantic Fallback via Name Resolution for Unmatched Symbols (Priority: P1)

**Goal**: Integrate SRI Name Resolution (`name-resolution-api`) and implement Flow B fallback in `BiologicalObjectBySymbol` when HGNC symbol lookup misses or fails, including Node Normalization, `HGNC:`/`UniProtKB:` extraction, local deduplication, single-pass complementary HGNC/UniProt enrichment without recursive normalization, and synonym/identifier merging.

**Independent Test**: Trigger `BiologicalObjectBySymbol` when `HGNCRepository#findSymbolInformation` returns `null` or throws; verify Name Resolution (`limit=1`), single Node Normalization call on returned `curie`, `HGNC:` prefix preservation, `UniProtKB:` prefix stripping, local deduplication check, single-pass complementary enrichment, synonym merging, and empty fallback when Name Resolution returns `[]`.

### Implementation for User Story 2

- [X] T016 [P] [US2] Create Jackson `record` DTO `NameResolutionItemDTO(String curie, String label, List<String> synonyms)` with `@JsonIgnoreProperties(ignoreUnknown = true)` in `src/main/java/com/biopatternsg/infrastructure/clients/model/name_resolution/NameResolutionItemDTO.java`
- [X] T017 [P] [US2] Create `NameResolutionHttpClient` (`@RegisterRestClient(configKey = "name-resolution-api")`, `GET /lookup?string={value}&limit={limit}` returning `List<NameResolutionItemDTO>`) in `src/main/java/com/biopatternsg/infrastructure/clients/external_clients/NameResolutionHttpClient.java`
- [X] T018 [P] [US2] Create stateless `public final` `NameResolutionMapper` with private constructor mapping `List<NameResolutionItemDTO>` (first non-null item) to `Optional<NameResolutionResult>` (filtering `null`/blank synonyms) in `src/main/java/com/biopatternsg/infrastructure/adapters/mappers/NameResolutionMapper.java`
- [X] T019 [US2] Create `@ApplicationScoped` `NameResolutionAdapter implements NameResolutionRepository` calling `NameResolutionHttpClient.lookup(symbol, 1)`, safely handling `null`/blank `symbol`, empty `[]` responses, and catching/logging client exceptions (sanitizing `\r`/`\n` in log inputs) in `src/main/java/com/biopatternsg/infrastructure/adapters/out/external_repositories/NameResolutionAdapter.java`
- [X] T020 [US2] Create package-private `@ApplicationScoped` `NameResolutionFallbackResolver` (3 constructor params: `NameResolutionRepository`, `BiologicalObjectRepository`, `ExternalBiologicalObjectEnricher`) implementing Flow B: `lookupBySymbol(symbol)` → `findNormalizedNode(curie)` → extract first `HGNC:*` (keep prefix) and first `UniProtKB:*` (strip `"UniProtKB:"`) → local deduplication check (`findByHgncId` / `findByUniprotId`, merging synonyms and identifiers if found locally) → single-pass `enrichFromDiscoveredIds(hgncId, uniprotId)` without re-calling Node Normalization (or baseline object using input `symbol` and Name Resolution `label`) → merge Name Resolution `synonyms` and `identifiers` in `src/main/java/com/biopatternsg/application/services/impl/biological_object_strategy/NameResolutionFallbackResolver.java`
- [X] T021 [US2] Update `BiologicalObjectBySymbol` (3 constructor params: `HGNCRepository`, `ExternalBiologicalObjectEnricher`, `NameResolutionFallbackResolver`) to delegate to `nameResolutionFallbackResolver.resolve(symbol)` whenever `hgncRepository.findSymbolInformation(symbol)` returns `null` or throws an exception in `src/main/java/com/biopatternsg/application/services/impl/biological_object_strategy/BiologicalObjectBySymbol.java`

**Checkpoint**: User Stories 1 and 2 (Flow A + Flow B) are both complete and adhere strictly to the max-3-parameter rule.

---

## Phase 5: User Story 3 - Unit Tests, Fault Tolerance Verification & Operational Documentation (Priority: P2)

**Goal**: Deliver full unit test coverage for both SRI adapters, both enrichment flows, persistence/DTO `identifiers` mapping, and synchronize `README.md` and `.agents/architecture.md`.

**Independent Test**: Run targeted unit tests and `ArchitectureLayerTest,DocumentationGovernanceTest` confirming 100% pass rate with zero architectural or documentation violations.

### Tests & Documentation for User Story 3

- [X] T022 [P] [US3] Create `NodeNormalizationAdapterTest` covering direct CURIE match, `{"<curie>": null}` entry, null/empty/blank/duplicate `equivalent_identifiers`, blank `curie`, and HTTP/network exception fault tolerance in `src/test/java/com/biopatternsg/infrastructure/adapters/out/external_repositories/NodeNormalizationAdapterTest.java`
- [X] T023 [P] [US3] Create `NameResolutionAdapterTest` covering valid first-item mapping, empty `[]` response, blank `symbol`, and HTTP/network exception fault tolerance in `src/test/java/com/biopatternsg/infrastructure/adapters/out/external_repositories/NameResolutionAdapterTest.java`
- [X] T024 [P] [US3] Create `NameResolutionFallbackResolverTest` covering Flow B end-to-end (`HGNC:` prefix kept, `UniProtKB:` prefix stripped, single-pass non-recursive Node Normalization, local deduplication merging synonyms & identifiers, baseline object when HGNC/UniProt return null, and empty result when Name Resolution returns empty) in `src/test/java/com/biopatternsg/application/services/impl/biological_object_strategy/NameResolutionFallbackResolverTest.java`
- [X] T025 [P] [US3] Update `ExternalBiologicalObjectEnricherTest`, `BiologicalObjectHandlersTest`, and `BiologicalObjectSearchTest` to verify Flow A CURIE formatting (`hgncId` vs `UniProtKB:<uniprotId>`), graceful Node Normalization degradation, Flow B symbol fallback integration, and `LOCAL_ONLY` isolation in `src/test/java/com/biopatternsg/application/services/impl/biological_object_strategy/`
- [X] T026 [P] [US3] Update `PersistenceMappersTest` and create `BiologicalObjectDtoMapperTest` verifying bidirectional `identifiers` mapping in `BiologicalObjectMapper` and `BiologicalObjectDetailDTO` exposure in `BiologicalObjectDtoMapper` under `src/test/java/com/biopatternsg/infrastructure/`
- [X] T027 [P] [US3] Update `README.md` (environment variables `NODE_NORMALIZATION_URL`, `NAME_RESOLUTION_URL` and External Biological APIs section) and `.agents/architecture.md` (Section 6 `BiologicalObjectCollection` `identifiers` field and Section 7 External Biological APIs)

**Checkpoint**: All unit tests and operational documentation are complete and synchronized.

---

## Phase 6: Polish & Verification Gates

**Purpose**: Run full build, unit tests, and architectural/documentation governance checks.

- [X] T028 Run `./mvnw clean compile`, `./mvnw test -Dtest=ArchitectureLayerTest,DocumentationGovernanceTest`, and full `./mvnw test` per `specs/008-node-normalization-enrichment/quickstart.md` confirming 0 failures and 0 violations

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: Starts immediately (`T001`).
- **Foundational (Phase 2)**: Depends on Setup (`T002`–`T007`, `T009` run in parallel; `T008` depends on `T002`/`T007`; `T010` depends on `T002`/`T009`) — BLOCKS User Stories 1 & 2.
- **User Story 1 (Phase 3)**: Depends on Phase 2 (`T011`–`T013` in parallel → `T014` → `T015`).
- **User Story 2 (Phase 4)**: Depends on Phase 2 and `T015` (`T016`–`T018` in parallel → `T019` → `T020` → `T021`).
- **User Story 3 (Phase 5)**: Depends on Phases 3 & 4 (`T022`–`T027` all run in parallel).
- **Polish (Phase 6)**: Depends on Phase 5 (`T028`).

### Parallel Opportunities

- **Phase 2**: `T002`, `T003`, `T004`, `T005`, `T006`, `T007`, and `T009` touch distinct files and run concurrently.
- **Phase 3 (US1)**: `T011`, `T012`, and `T013` run concurrently before `T014` and `T015`.
- **Phase 4 (US2)**: `T016`, `T017`, and `T018` run concurrently before `T019`, `T020`, and `T021`.
- **Phase 5 (US3)**: All 6 test and documentation tasks (`T022`–`T027`) run concurrently.

### Implementation Strategy

1. **MVP Increment (Phases 1–3)**: Delivers `identifiers` end-to-end across domain, persistence, detail DTO, and Flow A Node Normalization enrichment for all external lookups.
2. **High-Recall Increment (Phase 4)**: Adds SRI Name Resolution fallback (Flow B) with local deduplication and single-pass complementary enrichment.
3. **Verification & Docs Increment (Phases 5–6)**: Locks in behavior with unit tests, updates operational docs, and passes all Maven + ArchUnit + Documentation Governance gates.
