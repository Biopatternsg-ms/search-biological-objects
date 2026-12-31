# Implementation Plan: Rename PubMed Integration to Knowledge Base Service

**Branch**: `012-rename-knowledge-base-service` | **Date**: 2026-12-30 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/012-rename-knowledge-base-service/spec.md`

## Summary

Perform a coordinated cross-service rename of the outbound integration previously targeting `pubmed-integration` so that `search-biological-objects` connects to **`knowledge-base-service`** using `knowledge-base-service-api/mp-rest/url=${KNOWLEDGE_BASE_SERVICE_URL:http://knowledge-base-service:8080}` and `GET /knowledge-base/synonyms/{pipelineId}`. All outbound port, adapter, internal service wrapper, and REST client types (`PubmedIntegration*` / `QueryPubmedIntegration*`) are renamed to `KnowledgeBaseService*` / `QueryKnowledgeBaseService*`, covered by dedicated unit tests, and synchronized across `README.md` and `.agents/` documentation—while leaving the PubTator RabbitMQ consumer (`pubtator-objects-in`), inbound REST endpoints, and external HGNC `pubmed_id` metadata untouched.

## Technical Context

**Language/Version**: Java 21 (Quarkus 3.31.4)

**Primary Dependencies**: Quarkus REST Client Jackson (`quarkus-rest-client-jackson`), SmallRye Fault Tolerance (`@Retry`), Lombok, ArchUnit (`archunit-junit5`), JUnit 5, Mockito

**Storage**: N/A for this feature (MongoDB collections `biologicalObjects` and `minedObjects` are untouched)

**Testing**: JUnit 5 + Mockito unit tests, ArchUnit (`ArchitectureLayerTest`), documentation governance (`DocumentationGovernanceTest`) via `./mvnw test` on JDK 21

**Target Platform**: Linux server / Docker container (`eclipse-temurin:21-jre-jammy`)

**Project Type**: Microservice (Hexagonal Architecture / Ports & Adapters)

**Performance Goals**: Zero runtime performance regression; preserve existing `@Retry` fault-tolerance semantics and pagination pass-through (`page`, `size`)

**Constraints**: Must preserve strict Hexagonal Architecture boundaries (`ArchitectureLayerTest`), documentation governance (`DocumentationGovernanceTest`), `*Adapter` naming convention, max 3 parameters per method, and lockstep compatibility with `REQ-KBS-RENAME-01`

**Scale/Scope**: 5 renamed Java files in `src/main/java`, 1 property update in `src/main/resources/application.properties`, new unit test(s) under `src/test/java`, and 5 documentation files (`README.md`, `.agents/architecture.md`, `.agents/architecture-rules.md`, `.agents/use_cases/LaunchPipelineUseCase.md`)

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principle / Gate | Pre-Design Status | Post-Design Status | Verification |
|---|---|---|---|
| **I. Hexagonal Layer Isolation** | PASS | PASS | `KnowledgeBaseServiceRepository` resides in `domain.port.out.external_repositories` with zero framework imports; `KnowledgeBaseServiceHttpClient`, `QueryKnowledgeBaseService*`, and `KnowledgeBaseServiceAdapter` stay strictly in `infrastructure`. |
| **II. Use Cases & Application Services Encapsulation** | PASS | PASS | No Use Cases or Application Services bypass ports; no new Use Cases added. |
| **III. Zero Business Logic in Delivery & Outbound Adapters** | PASS | PASS | `KnowledgeBaseServiceAdapter` only delegates to `QueryKnowledgeBaseService` and converts `PaginatedResultDTO<PipelineSynonymDTO>` into domain `PaginatedResult<PipelineSynonym>`. |
| **IV. Java 21 Clean Code & Method Discipline** | PASS | PASS | `getSynonyms(String pipelineId, int page, int size)` keeps exactly 3 parameters; constructor injection (`private final`); immutable `.toList()` with method reference helper; zero unused imports/fields; explicit `record` DTOs/models. |
| **V. Stateless Pure Mappers & Naming Conventions** | PASS | PASS | Outbound adapter ends with `Adapter` (`KnowledgeBaseServiceAdapter`); no ArchUnit naming violations. |
| **Quality Gates (`ArchitectureLayerTest`, `DocumentationGovernanceTest`)** | PASS | PASS | Verified via `./mvnw clean compile` and `./mvnw test` on JDK 21. |

## Project Structure

### Documentation (this feature)

```text
specs/012-rename-knowledge-base-service/
├── plan.md              # This file (/speckit-plan command output)
├── research.md          # Phase 0 output (/speckit-plan command)
├── data-model.md        # Phase 1 output (/speckit-plan command)
├── quickstart.md        # Phase 1 output (/speckit-plan command)
├── contracts/           # Phase 1 output (/speckit-plan command)
│   └── knowledge-base-client-contract.md
└── tasks.md             # Phase 2 output (/speckit-tasks command - NOT created by /speckit-plan)
```

### Source Code (repository root)

```text
src/
├── main/
│   ├── java/com/biopatternsg/
│   │   ├── domain/
│   │   │   ├── models/
│   │   │   │   ├── PaginatedResult.java                       # Unchanged domain record
│   │   │   │   └── PipelineSynonym.java                       # Unchanged domain record
│   │   │   └── port/out/external_repositories/
│   │   │       └── KnowledgeBaseServiceRepository.java        # Renamed from PubmedIntegrationRepository.java
│   │   └── infrastructure/
│   │       ├── adapters/out/external_repositories/
│   │       │   └── KnowledgeBaseServiceAdapter.java           # Renamed from PubmedIntegrationAdapter.java
│   │       ├── clients/internal_clients/
│   │       │   └── KnowledgeBaseServiceHttpClient.java        # Renamed from PubmedIntegrationHttpClient.java
│   │       ├── dtos/
│   │       │   ├── PaginatedResultDTO.java                    # Unchanged DTO record
│   │       │   └── PipelineSynonymDTO.java                    # Unchanged DTO record
│   │       └── internal_services/
│   │           ├── QueryKnowledgeBaseService.java             # Renamed from QueryPubmedIntegration.java
│   │           └── impl/
│   │               └── QueryKnowledgeBaseServiceImpl.java     # Renamed from QueryPubmedIntegrationImpl.java
│   └── resources/
│       └── application.properties                             # knowledge-base-service-api/mp-rest/url
└── test/
    └── java/
        ├── archtest/
        │   ├── ArchitectureLayerTest.java                     # Existing ArchUnit gate
        │   └── DocumentationGovernanceTest.java               # Existing Docs gate
        └── com/biopatternsg/infrastructure/
            ├── adapters/out/external_repositories/
            │   └── KnowledgeBaseServiceAdapterTest.java       # New unit test for adapter + client annotations
            └── internal_services/impl/
                └── QueryKnowledgeBaseServiceImplTest.java     # New unit test for wrapper delegation

README.md                                                      # Updated service & env var docs
.agents/
├── architecture.md                                            # Updated architecture overview & integrations
├── architecture-rules.md                                      # Updated internal service list
└── use_cases/
    └── LaunchPipelineUseCase.md                               # Updated outbound port/service references
```

**Structure Decision**: Preserve the existing single-module Quarkus Hexagonal Architecture layout under `src/main/java/com/biopatternsg/` and `src/test/java/com/biopatternsg/`. Each renamed component remains in its exact architectural layer package (`domain.port.out.external_repositories`, `infrastructure.clients.internal_clients`, `infrastructure.internal_services`, `infrastructure.internal_services.impl`, `infrastructure.adapters.out.external_repositories`) to maintain full compliance with `ArchitectureLayerTest`.

## Complexity Tracking

No Constitution Check violations. No complexity exceptions required.
