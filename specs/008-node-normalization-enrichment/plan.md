# Implementation Plan: Biological Object Enrichment via SRI Node Normalization & Name Resolution

**Branch**: `008-node-normalization-enrichment` | **Date**: 2026-12-18 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/008-node-normalization-enrichment/spec.md`

## Summary

Integrate two external SRI Translator APIs—**SRI Node Normalization** (`node-normalization-api`) and **SRI Name Resolution** (`name-resolution-api`)—following strict Hexagonal Architecture. Extend `BiologicalObject`, `BiologicalObjectCollection`, `BiologicalObjectMapper`, `BiologicalObjectDetailDTO`, and `BiologicalObjectDtoMapper` with deduplicated cross-database `identifiers`. Enrich all standard external lookups (Flow A) via `ExternalBiologicalObjectEnricher` with a single Node Normalization query (`hgncId` as-is or `UniProtKB:<uniprotId>`), and add a dedicated `NameResolutionFallbackResolver` (Flow B) invoked by `BiologicalObjectBySymbol` when HGNC misses, performing Name Resolution (`limit=1`), single-pass Node Normalization, local deduplication against `BiologicalObjectRepository`, complementary HGNC/UniProt enrichment without recursive normalization, and synonym/identifier merging.

## Technical Context

**Language/Version**: Java 21  
**Primary Dependencies**: Quarkus 3.31.4 (`quarkus-arc`, `quarkus-rest`, `quarkus-rest-jackson`, `quarkus-rest-client-jackson`), Lombok 1.18.36, Jackson, SLF4J  
**Storage**: MongoDB via Quarkus Panache (`BiologicalObjectCollection` extended with `List<String> identifiers`)  
**Testing**: JUnit 5 (`quarkus-junit5`, `quarkus-junit5-mockito`), Mockito, ArchUnit 1.4.1 (`ArchitectureLayerTest`, `DocumentationGovernanceTest`)  
**Target Platform**: Linux JVM microservice (`services/search-biological-objects`)  
**Project Type**: Hexagonal microservice (Ports & Adapters)  
**Performance Goals**: At most 1 Node Normalization HTTP call per external resolution (zero recursive calls in Flow B); zero external calls on `LOCAL_ONLY` lookups (`findByTypeAndValue`)  
**Constraints**: Maximum 3 parameters per constructor/method (Constitution Principle IV); zero framework dependencies in `domain.*`; `public final` static mappers with private constructors; `*Adapter` naming for outbound adapters; graceful fault-tolerant degradation on SRI API errors  
**Scale/Scope**: Domain model + 2 new outbound ports + 2 new REST clients/adapters/mappers + `ExternalBiologicalObjectEnricher` & `NameResolutionFallbackResolver` + persistence/DTO `identifiers` mapping + unit tests + `application.properties`, `README.md`, and `.agents/architecture.md`

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principle | Pre-Design Status | Post-Design Status | Verification |
|---|---|---|---|
| **I. Hexagonal Layer Isolation** | PASS | PASS | `NodeNormalizationRepository`, `NameResolutionRepository`, `NormalizedNodeResult`, and `NameResolutionResult` reside in `domain.*` with zero Jakarta/Quarkus/Jackson/BSON imports. REST clients, Jackson DTOs, and adapters reside exclusively in `infrastructure.*`. |
| **II. Use Cases & Application Services Encapsulation** | PASS | PASS | All orchestration logic resides inside `application.services.impl.biological_object_strategy` (`ExternalBiologicalObjectEnricher`, `NameResolutionFallbackResolver`, `BiologicalObjectBySymbol`). No controllers or use cases depend on concrete implementations. |
| **III. Zero Business Logic in Delivery & Outbound Adapters** | PASS | PASS | `NodeNormalizationAdapter` and `NameResolutionAdapter` only call REST clients, handle transport/null edge cases safely, and map client DTOs to pure domain records via static mappers. |
| **IV. Java 21 Clean Code & Method Discipline** | PASS | PASS | Every constructor and method has ≤ 3 parameters (`ExternalBiologicalObjectEnricher`: 3, `NameResolutionFallbackResolver`: 3, `BiologicalObjectBySymbol`: 3). Java `record` types provide explicit `toString()`. Private helpers avoid multi-line lambdas. |
| **V. Stateless Pure Mappers & Naming Conventions** | PASS | PASS | `NodeNormalizationMapper` and `NameResolutionMapper` are `public final` utility classes with private constructors and zero CDI annotations. Outbound adapters end with `Adapter` (`NodeNormalizationAdapter`, `NameResolutionAdapter`). |
| **Workflow & Quality Gates** | PASS | PASS | Plan includes `./mvnw clean compile`, comprehensive unit tests, `./mvnw test -Dtest=ArchitectureLayerTest,DocumentationGovernanceTest`, and updates to `README.md` and `.agents/architecture.md`. |

## Project Structure

### Documentation (this feature)

```text
specs/008-node-normalization-enrichment/
├── plan.md                                      # This file (/speckit-plan output)
├── research.md                                  # Phase 0 research decisions
├── data-model.md                                # Phase 1 domain/persistence/client models & rules
├── quickstart.md                                # Phase 1 validation guide
├── contracts/
│   └── sri-external-apis.md                     # Phase 1 port & SRI REST contracts
└── tasks.md                                     # Phase 2 output (/speckit-tasks - not created here)
```

### Source Code (repository root)

```text
src/main/java/com/biopatternsg/
├── domain/
│   ├── models/
│   │   ├── BiologicalObject.java                                         # Updated: identifiers + addIdentifiers(...)
│   │   └── external_entities/
│   │       ├── NormalizedNodeResult.java                                 # New: pure domain record
│   │       └── NameResolutionResult.java                                 # New: pure domain record
│   └── port/out/external_repositories/
│       ├── NodeNormalizationRepository.java                              # New: outbound port
│       └── NameResolutionRepository.java                                 # New: outbound port
├── application/services/impl/biological_object_strategy/
│   ├── ExternalBiologicalObjectEnricher.java                             # Updated: Flow A Node Normalization + single-pass complementary helper
│   ├── NameResolutionFallbackResolver.java                               # New: Flow B Name Resolution + Node Norm + local dedup + complementary enrichment
│   └── BiologicalObjectBySymbol.java                                     # Updated: delegates HGNC misses/errors to NameResolutionFallbackResolver
└── infrastructure/
    ├── adapters/
    │   ├── dtos/
    │   │   └── BiologicalObjectDetailDTO.java                            # Updated: expose identifiers
    │   ├── mappers/
    │   │   ├── BiologicalObjectDtoMapper.java                            # Updated: map identifiers to detail DTO
    │   │   ├── NodeNormalizationMapper.java                              # New: static pure mapper
    │   │   └── NameResolutionMapper.java                                 # New: static pure mapper
    │   └── out/external_repositories/
    │       ├── NodeNormalizationAdapter.java                             # New: fault-tolerant outbound adapter
    │       └── NameResolutionAdapter.java                                # New: fault-tolerant outbound adapter
    ├── clients/
    │   ├── external_clients/
    │   │   ├── NodeNormalizationHttpClient.java                          # New: MicroProfile REST client
    │   │   └── NameResolutionHttpClient.java                             # New: MicroProfile REST client
    │   └── model/
    │       ├── node_normalization/
    │       │   ├── NormalizedNodeDTO.java                                # New: Jackson record
    │       │   ├── NormalizedNodeIdDTO.java                              # New: Jackson record
    │       │   └── EquivalentIdentifierDTO.java                          # New: Jackson record
    │       └── name_resolution/
    │           └── NameResolutionItemDTO.java                            # New: Jackson record
    └── mongo_db/
        ├── collections/
        │   └── BiologicalObjectCollection.java                           # Updated: identifiers field
        └── mappers/
            └── BiologicalObjectMapper.java                               # Updated: bidirectional identifiers mapping

src/main/resources/
└── application.properties                                                # Updated: node-normalization-api & name-resolution-api URLs

src/test/java/com/biopatternsg/
├── application/services/impl/biological_object_strategy/
│   ├── ExternalBiologicalObjectEnricherTest.java                         # Updated: Flow A & single-pass enrichment tests
│   ├── NameResolutionFallbackResolverTest.java                           # New: Flow B, dedup, non-recursive, fallback tests
│   ├── BiologicalObjectHandlersTest.java                                 # Updated: BiologicalObjectBySymbol fallback integration
│   └── BiologicalObjectSearchTest.java                                   # Updated: end-to-end chain tests with fallback
└── infrastructure/
    ├── adapters/
    │   ├── mappers/BiologicalObjectDtoMapperTest.java                    # New/Updated: identifiers mapping in detail DTO
    │   └── out/external_repositories/
    │       ├── NodeNormalizationAdapterTest.java                         # New: {"<curie>": null}, dedup, error handling
    │       └── NameResolutionAdapterTest.java                            # New: [], mapping, error handling
    └── mongo_db/mappers/PersistenceMappersTest.java                      # Updated: identifiers persistence mapping

README.md                                                                 # Updated: SRI env vars & external API docs
.agents/architecture.md                                                   # Updated: Section 7 external APIs & Section 6 collection fields
```

**Structure Decision**: Extend the existing Hexagonal Architecture packages directly, placing pure ports/records in `domain.*`, enrichment/fallback orchestration in `application.services.impl.biological_object_strategy`, and MicroProfile REST clients/DTOs/mappers/adapters in `infrastructure.*` to ensure 100% compliance with `ArchitectureLayerTest`.

## Complexity Tracking

> No Constitution Check violations. All gates pass without exceptions.
