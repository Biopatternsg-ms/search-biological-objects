# Implementation Plan: Biological Object Resolution Refactoring (Chain of Responsibility & `local_*` Naming)

**Branch**: `007-biological-object-chain-refactoring` | **Date**: 2026-12-18 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/007-biological-object-chain-refactoring/spec.md`

## Summary

Refactor `com.biopatternsg.application.services.impl.biological_object_strategy` to replace the overlapping Strategy (`BuildBiologicalObjectStrategy`, `BiologicalObjectContext`) and mutable Chain of Responsibility (`ChainResponsibility` with `setNext`/`getNext`) with a single, stateless, priority-ordered Chain of Responsibility (`BiologicalObjectChainHandler` + `BiologicalObjectSearchScope`) injected via Quarkus ArC `@All List<BiologicalObjectChainHandler>` into `BiologicalObjectSearch`. Simultaneously rename outdated `user_*` handlers and enum values to `local_*`, consolidate duplicated external HGNC/UniProt/GO enrichment into `ExternalBiologicalObjectEnricher`, fix runtime null-safety and missing `geneFamilies` defects, add comprehensive unit tests, and synchronize `.agents/` documentation.

## Technical Context

**Language/Version**: Java 21  
**Primary Dependencies**: Quarkus 3.31.4 (`quarkus-arc`, `quarkus-rest`, `quarkus-rest-jackson`, `quarkus-rest-client-jackson`), Lombok 1.18.36, SLF4J  
**Storage**: MongoDB via Quarkus Panache (accessed strictly through existing `BiologicalObjectRepository` outbound port; schema and queries unchanged)  
**Testing**: JUnit 5 (`quarkus-junit5`, `quarkus-junit5-mockito`), Mockito, ArchUnit 1.4.1 (`ArchitectureLayerTest`, `DocumentationGovernanceTest`)  
**Target Platform**: Linux JVM microservice (`services/search-biological-objects`)  
**Project Type**: Hexagonal microservice (Ports & Adapters)  
**Performance Goals**: Zero external HTTP calls during `LOCAL_ONLY` lookups (`findByTypeAndValue`), and short-circuiting on first local hit during `ALL` resolution (`request`)  
**Constraints**: Maximum 3 constructor/method parameters (Constitution Principle IV); zero mutable state on `@ApplicationScoped` beans; strict hexagonal layer isolation (`ArchitectureLayerTest`); synchronized use-case docs (`DocumentationGovernanceTest`)  
**Scale/Scope**: Single application-layer package (`com.biopatternsg.application.services.impl.biological_object_strategy`), 1 unit test package, and 2 `.agents/` documentation files

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principle | Pre-Design Status | Post-Design Status | Verification |
|---|---|---|---|
| **I. Hexagonal Layer Isolation** | PASS | PASS | All refactored classes reside in `application.services.impl.biological_object_strategy`, depend only on `domain..` and `application.services.*`, and never import `infrastructure..`, `jakarta.ws.rs..`, `io.quarkus.mongodb..`, or `org.bson..`. |
| **II. Use Cases & Application Services Encapsulation** | PASS | PASS | `FindBiologicalObjectUseCase` continues to depend exclusively on `BiologicalObjectSearchService` interface; `BiologicalObjectSearch` encapsulates the chain implementation. |
| **III. Zero Business Logic in Delivery & Outbound Adapters** | PASS | PASS | No changes to REST Controllers or Outbound Adapters; invalid type/config validation throws `ApiException` inside Application. |
| **IV. Java 21 Clean Code & Method Discipline** | PASS | PASS | Eliminates the 7-parameter constructor in `BiologicalObjectSearch` (now 1 parameter: `@All List<BiologicalObjectChainHandler>`), uses `private final` constructor injection, single-expression streams/method references, null/blank guards, and removes mutable singleton fields. |
| **V. Stateless Pure Mappers & Naming Conventions** | PASS | PASS | No mappers modified; `ExternalBiologicalObjectEnricher` is an application helper in `biological_object_strategy` (not `..mappers..`); no naming convention regressions. |
| **Workflow & Quality Gates** | PASS | PASS | Plan includes `./mvnw clean compile`, new unit tests, `./mvnw test -Dtest=ArchitectureLayerTest,DocumentationGovernanceTest`, and `.agents/` documentation updates. |

## Project Structure

### Documentation (this feature)

```text
specs/007-biological-object-chain-refactoring/
├── plan.md                                      # This file (/speckit-plan output)
├── research.md                                  # Phase 0 research decisions
├── data-model.md                                # Phase 1 entities, handlers, validation rules
├── quickstart.md                                # Phase 1 validation guide
├── contracts/
│   └── biological-object-search-service.md      # Phase 1 service & endpoint behavior contract
└── tasks.md                                     # Phase 2 output (/speckit-tasks - not created here)
```

### Source Code (repository root)

```text
src/main/java/com/biopatternsg/application/services/
├── BiologicalObjectSearchService.java                          # Existing interface (unchanged)
└── impl/biological_object_strategy/
    ├── BiologicalObjectEnum.java                               # Updated: local_* values + Optional lookup
    ├── BiologicalObjectSearchScope.java                        # New: ALL, LOCAL_ONLY
    ├── BiologicalObjectChainHandler.java                       # New: stateless ordered handler contract
    ├── ExternalBiologicalObjectEnricher.java                   # New: shared HGNC/UniProt/GO enricher
    ├── BiologicalObjectSearch.java                             # Refactored: @All List<BiologicalObjectChainHandler>, scope dispatch, centralized fallback
    ├── BiologicalObjectByLocalUniprotId.java                   # Renamed from BiologicalObjectByUserUniprotId (order 10)
    ├── BiologicalObjectByLocalHgncId.java                      # Renamed from BiologicalObjectByUserHgncId (order 20)
    ├── BiologicalObjectByLocalSymbol.java                      # Renamed from BiologicalObjectByUserSymbol (order 30)
    ├── BiologicalObjectByUniprotId.java                        # Refactored: stateless, uses enricher, sets geneFamilies (order 40)
    ├── BiologicalObjectByHgncId.java                           # Refactored: stateless, uses enricher, null-safe (order 50)
    ├── BiologicalObjectBySymbol.java                           # Refactored: stateless, uses enricher, null/blank guard + @Slf4j (order 60)
    ├── [DELETE] BuildBiologicalObjectStrategy.java
    ├── [DELETE] BiologicalObjectContext.java
    ├── [DELETE] ChainResponsibility.java
    ├── [DELETE] BiologicalObjectByUserUniprotId.java
    ├── [DELETE] BiologicalObjectByUserHgncId.java
    └── [DELETE] BiologicalObjectByUserSymbol.java

src/test/java/com/biopatternsg/application/services/impl/biological_object_strategy/
├── BiologicalObjectSearchTest.java                             # New: priority order, LOCAL_ONLY scope, validation, fallback
├── ExternalBiologicalObjectEnricherTest.java                   # New: HGNC/UniProt enrichment, geneFamilies, null-safety
└── BiologicalObjectHandlersTest.java                           # New: local & external handlers, blank guards, exception resilience

.agents/
├── architecture.md                                             # Updated: Sections 3 & 5
└── use_cases/
    └── FindBiologicalObjectUseCase.md                          # Updated: unified chain & local_* types
```

**Structure Decision**: Keep all refactored resolution components inside the existing `com.biopatternsg.application.services.impl.biological_object_strategy` package to minimize blast radius, preserve package-private encapsulation for `BiologicalObjectChainHandler`, `BiologicalObjectSearchScope`, and `ExternalBiologicalObjectEnricher`, and avoid any public API breakage outside the application service implementation layer.

## Complexity Tracking

> No Constitution Check violations. All gates pass without exceptions.
