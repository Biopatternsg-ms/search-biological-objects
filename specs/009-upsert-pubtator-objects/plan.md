# Implementation Plan: Upsert Biological Objects from PubTator

**Branch**: `009-upsert-pubtator-objects` | **Date**: 2026-12-23 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/009-upsert-pubtator-objects/spec.md`

## Summary

Add asynchronous batch ingestion (`POST /biological-object/pubtator`) and `biotypes` support to `search-biological-objects` so literature-mining pipelines can upsert PubTator-discovered biological objects without blocking or creating duplicates. Incoming batches immediately return `202 Accepted` with `PubtatorObjectsAcceptedResponse` (short-circuiting background dispatch for empty/null batches). Background execution propagates the caller's CDI request context and `SessionUtil` headers, processes items sequentially, performs case-insensitive exact local synonym lookup (`findBySynonymIgnoreCase`), merges trimmed UPPERCASE deduplicated `biotypes` and missing `synonyms`, falls back to `BiologicalObjectSearchService.request(...)` with a duplicate-prevention guard (`id != null` updates vs. `id == null` saves + Gene Ontology/MeSH tree builds), isolates per-item and ontology errors, and emits structured start/completion batch metrics logs.

## Technical Context

**Language/Version**: Java 21  
**Primary Dependencies**: Quarkus 3.31.4 (REST / JAX-RS, ArC CDI, MicroProfile OpenAPI, MongoDB Panache), Lombok, SLF4J  
**Storage**: MongoDB (`biologicalObjects` collection via `BiologicalObjectCollection` and `BiologicalObjectRepositoryDB`)  
**Testing**: JUnit 5, Mockito, ArchUnit (`ArchitectureLayerTest`, `DocumentationGovernanceTest`)  
**Target Platform**: Linux server (containerized Quarkus microservice)  
**Project Type**: web-service (Hexagonal Architecture microservice)  
**Performance Goals**: Immediate non-blocking `202 Accepted` response upon batch submission; sequential intra-batch processing to guarantee zero duplicate documents  
**Constraints**: Strict Hexagonal Architecture (`ArchitectureLayerTest`), max 3 parameters per method, static stateless pure mappers, English use-case documentation (`DocumentationGovernanceTest`)  
**Scale/Scope**: Single microservice (`services/search-biological-objects`), 1 new REST endpoint (`POST /biological-object/pubtator`), 1 new inbound port/use case/application service, 1 new async dispatcher, 1 new repository query method, `biotypes` field addition across domain/persistence/detail DTO

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

- **Principle I — Hexagonal Layer Isolation (NON-NEGOTIABLE)**:
  - *Pre-Design*: `PubtatorBiologicalObject` record and `UpsertPubtatorBiologicalObjects` inbound port live in `domain.*` with zero framework imports. `BiologicalObjectRepository.findBySynonymIgnoreCase` is added to `domain.port.out.repositories`. `PubtatorBiologicalObjectService` / `Impl` and `UpsertPubtatorBiologicalObjectsUseCase` live in `application.*` depending only on `domain.*` and `application.services.*`. **PASS**
  - *Post-Design*: Verified across [data-model.md](data-model.md) and source tree below; zero cross-layer violations. **PASS**
- **Principle II — Use Cases & Application Services Encapsulation**:
  - *Pre-Design*: Entry point is `UpsertPubtatorBiologicalObjects` inbound port implemented by `UpsertPubtatorBiologicalObjectsUseCase`, which validates empty/null input and delegates batch orchestration to `PubtatorBiologicalObjectService` interface (implemented by `@ApplicationScoped PubtatorBiologicalObjectServiceImpl`). Controller/dispatcher never inject application services directly. **PASS**
  - *Post-Design*: Verified; `AsyncPubtatorObjectsDispatcher` depends strictly on `UpsertPubtatorBiologicalObjects` inbound port and `SessionUtil`. **PASS**
- **Principle III — Zero Business Logic in Delivery & Outbound Adapters**:
  - *Pre-Design*: `BiologicalObjectController` contains zero `if/else`, `Arc.container()`, `CompletableFuture`, or `SessionUtil` logic—it maps DTOs via static `BiologicalObjectDtoMapper`, calls `AsyncPubtatorObjectsDispatcher.dispatch(...)`, and returns `202 Accepted`. `BiologicalObjectRepositoryAdapter` converts MongoDB collections to Domain Models. **PASS**
  - *Post-Design*: Verified; even empty-batch short-circuiting lives in `AsyncPubtatorObjectsDispatcher` / `UpsertPubtatorBiologicalObjectsUseCase`, keeping the controller completely branch-free. **PASS**
- **Principle IV — Java 21 Clean Code & Method Discipline**:
  - *Pre-Design*: All new/modified methods accept ≤ 3 parameters (batch counters encapsulated in a private `BatchMetrics` holder); constructor injection via `@RequiredArgsConstructor`; explicit `toString()` via Java `record` or `@ToString`; empty lists (`List.of()`) instead of `null`; clean single-expression stream lambdas. **PASS**
  - *Post-Design*: Verified across all planned signatures. **PASS**
- **Principle V — Stateless Pure Mappers & Naming Conventions**:
  - *Pre-Design*: `BiologicalObjectMapper` and `BiologicalObjectDtoMapper` remain `public final` with private constructors and `public static` pure methods. New classes follow ArchUnit suffixes: `UpsertPubtatorBiologicalObjectsUseCase`, `BiologicalObjectController`, `BiologicalObjectRepositoryAdapter`. **PASS**
  - *Post-Design*: Verified against `ArchitectureLayerTest`. **PASS**
- **Workflow & Documentation Governance Gates**:
  - Create `.agents/use_cases/UpsertPubtatorBiologicalObjectsUseCase.md` strictly in English with Mermaid `sequenceDiagram`, index it in `.agents/use_cases/README.md` and Section 5 of `.agents/architecture.md`, and add `POST /biological-object/pubtator` to `README.md`. Verify with `./mvnw clean compile` and `./mvnw test -Dtest=ArchitectureLayerTest,DocumentationGovernanceTest`. **PASS**

## Project Structure

### Documentation (this feature)

```text
specs/009-upsert-pubtator-objects/
├── plan.md                              # This file (/speckit-plan output)
├── research.md                          # Phase 0 technical decisions
├── data-model.md                        # Phase 1 domain/persistence/DTO model & state flow
├── quickstart.md                        # Phase 1 validation & smoke-test guide
├── contracts/
│   └── pubtator-upsert-api.yaml         # Phase 1 OpenAPI 3.0 contract
├── checklists/
│   └── requirements.md                  # Spec quality checklist
└── tasks.md                             # Phase 2 output (/speckit-tasks)
```

### Source Code (repository root)

```text
src/main/java/com/biopatternsg/
├── domain/
│   ├── models/
│   │   ├── BiologicalObject.java                                  # [MODIFY] Add biotypes + addBiotypes(...)
│   │   └── PubtatorBiologicalObject.java                          # [NEW] Immutable domain input record
│   └── port/
│       ├── in/
│       │   └── UpsertPubtatorBiologicalObjects.java               # [NEW] Inbound port
│       └── out/repositories/
│           └── BiologicalObjectRepository.java                    # [MODIFY] Add findBySynonymIgnoreCase(String)
├── application/
│   ├── services/
│   │   ├── PubtatorBiologicalObjectService.java                   # [NEW] Application service interface
│   │   └── impl/
│   │       └── PubtatorBiologicalObjectServiceImpl.java           # [NEW] Sequential upsert + metrics + resilience
│   └── usecase/
│       └── UpsertPubtatorBiologicalObjectsUseCase.java            # [NEW] Lightweight orchestrator use case
└── infrastructure/
    ├── adapters/
    │   ├── dtos/
    │   │   ├── BiologicalObjectDetailDTO.java                     # [MODIFY] Add List<String> biotypes
    │   │   ├── PubtatorBiologicalObjectRequest.java               # [NEW] Request item record
    │   │   └── PubtatorObjectsAcceptedResponse.java               # [NEW] 202 Accepted response record
    │   ├── in/
    │   │   ├── AsyncPubtatorObjectsDispatcher.java                # [NEW] Async ManagedContext + SessionUtil dispatcher
    │   │   └── restcontrollers/
    │   │       └── BiologicalObjectController.java                # [MODIFY] Add POST /biological-object/pubtator
    │   ├── mappers/
    │   │   └── BiologicalObjectDtoMapper.java                     # [MODIFY] Map biotypes + pubtator request mappers
    │   └── out/repositories/
    │       └── BiologicalObjectRepositoryAdapter.java             # [MODIFY] Implement findBySynonymIgnoreCase
    └── mongo_db/
        ├── collections/
        │   └── BiologicalObjectCollection.java                    # [MODIFY] Add List<String> biotypes
        ├── mappers/
        │   └── BiologicalObjectMapper.java                        # [MODIFY] Bidirectional biotypes mapping
        └── repositories/
            └── BiologicalObjectRepositoryDB.java                  # [MODIFY] Add findBySynonymIgnoreCase regex query

src/test/java/com/biopatternsg/
├── domain/models/
│   └── BiologicalObjectTest.java                                  # [NEW] addBiotypes normalization & deduplication tests
├── application/
│   ├── services/impl/
│   │   └── PubtatorBiologicalObjectServiceImplTest.java           # [NEW] Upsert, dedup guard, ontologies, fault isolation
│   └── usecase/
│       └── UpsertPubtatorBiologicalObjectsUseCaseTest.java        # [NEW] Precondition & delegation tests
└── infrastructure/
    ├── adapters/
    │   ├── in/
    │   │   ├── AsyncPubtatorObjectsDispatcherTest.java            # [NEW] Empty short-circuit + async context propagation
    │   │   └── restcontrollers/
    │   │       └── BiologicalObjectControllerTest.java            # [MODIFY] POST /pubtator 202 response & mapping tests
    │   ├── mappers/
    │   │   └── BiologicalObjectDtoMapperTest.java                 # [MODIFY] biotypes & pubtator mapper tests
    │   └── out/repositories/
    │       └── BiologicalObjectRepositoryAdapterTest.java         # [NEW] Case-insensitive escaped regex query tests
    └── mongo_db/mappers/
        └── PersistenceMappersTest.java                            # [MODIFY] Bidirectional biotypes mapping tests

.agents/
├── architecture.md                                                # [MODIFY] Add UpsertPubtatorBiologicalObjectsUseCase to §5
└── use_cases/
    ├── README.md                                                  # [MODIFY] Index UpsertPubtatorBiologicalObjectsUseCase.md
    └── UpsertPubtatorBiologicalObjectsUseCase.md                  # [NEW] English use-case doc with sequenceDiagram
README.md                                                          # [MODIFY] Add POST /biological-object/pubtator to REST overview
```

**Structure Decision**: Single Hexagonal Architecture Quarkus microservice (`services/search-biological-objects`), preserving existing `domain` / `application` / `infrastructure` packages and governance documentation structure.

## Complexity Tracking

No Constitution violations — table not required.
