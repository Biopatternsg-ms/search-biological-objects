# Implementation Plan: Remove Unused Knowledge Base Service Outbound Client

**Branch**: `013-remove-unused-kb-client` | **Date**: 2026-12-31 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/013-remove-unused-kb-client/spec.md`

## Summary

Remove the orphaned outbound HTTP integration chain toward `knowledge-base-service` (`KnowledgeBaseServiceRepository`, `KnowledgeBaseServiceAdapter`, `QueryKnowledgeBaseService`, `QueryKnowledgeBaseServiceImpl`, `KnowledgeBaseServiceHttpClient`), its synonym models (`PipelineSynonym`, `PipelineSynonymDTO`), the unused `UnmatchedSynonymService` (`UnmatchedSynonymService`, `UnmatchedSynonymServiceImpl`), their exclusive unit tests (`KnowledgeBaseServiceAdapterTest`, `QueryKnowledgeBaseServiceImplTest`), and the stale `knowledge-base-service-api/mp-rest/url` configuration in `application.properties`. Synchronize `README.md` and `.agents/` documentation to reflect that `search-biological-objects` no longer makes outbound HTTP calls to `knowledge-base-service`, while preserving the RabbitMQ PubTator consumer (`pubtator-objects-in`) and all active integrations untouched.

## Technical Context

**Language/Version**: Java 21 (Quarkus 3.31.4)

**Primary Dependencies**: Quarkus REST Client Jackson, MongoDB Panache, SmallRye Reactive Messaging RabbitMQ, ArchUnit (`archunit-junit5`), JUnit 5, Mockito

**Storage**: N/A (MongoDB collections `biologicalObjects` and `minedObjects` are untouched)

**Testing**: JUnit 5 + Mockito unit tests, ArchUnit (`ArchitectureLayerTest`), and documentation governance (`DocumentationGovernanceTest`) via `./mvnw clean test` on JDK 21

**Target Platform**: Linux server / Docker container (`eclipse-temurin:21-jre-jammy`)

**Project Type**: Microservice (Hexagonal Architecture / Ports & Adapters)

**Performance Goals**: Zero runtime performance regression; reduced CDI bean / REST client registration overhead on startup

**Constraints**: Must pass `ArchitectureLayerTest` and `DocumentationGovernanceTest` with zero violations; must not alter RabbitMQ PubTator consumer settings, `BiologicalObjectController` routes, `config-and-control`, or `ontologies` HTTP clients

**Scale/Scope**: 9 deleted Java files in `src/main/java`, 2 deleted test files in `src/test/java`, 1 removed property in `src/main/resources/application.properties`, and 4 updated documentation files (`README.md`, `.agents/architecture.md`, `.agents/architecture-rules.md`, `.agents/use_cases/LaunchPipelineUseCase.md`)

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principle / Gate | Pre-Design Status | Post-Design Status | Verification |
|---|---|---|---|
| **I. Hexagonal Layer Isolation** | PASS | PASS | Deleting an entire unused vertical slice (outbound port, adapter, wrapper, HTTP client, DTO, domain model, and unused app service) leaves all remaining layer boundaries intact. |
| **II. Use Cases & Application Services Encapsulation** | PASS | PASS | `UnmatchedSynonymService` has zero callers in any Use Case or Application Service; removing it simplifies `application.services`. |
| **III. Zero Business Logic in Delivery & Outbound Adapters** | PASS | PASS | No controllers or active adapters are altered. |
| **IV. Java 21 Clean Code & Method Discipline** | PASS | PASS | Removes dead code and unused CDI beans. |
| **V. Stateless Pure Mappers & Naming Conventions** | PASS | PASS | All remaining `*UseCase`, `*Controller`, `*Adapter`, and static mappers comply with ArchUnit rules. |
| **Quality Gates (`ArchitectureLayerTest`, `DocumentationGovernanceTest`)** | PASS | PASS | Verified via `./mvnw clean compile` and `./mvnw test` on JDK 21. |

## Project Structure

### Documentation (this feature)

```text
specs/013-remove-unused-kb-client/
├── plan.md              # This file (/speckit-plan command output)
├── research.md          # Phase 0 output (/speckit-plan command)
├── data-model.md        # Phase 1 output (/speckit-plan command)
├── quickstart.md        # Phase 1 output (/speckit-plan command)
├── contracts/           # Phase 1 output (/speckit-plan command)
│   └── cleanup-scope-contract.md
└── tasks.md             # Phase 2 output (/speckit-tasks command - NOT created by /speckit-plan)
```

### Source Code (repository root — files affected by deletion/update)

```text
src/
├── main/
│   ├── java/com/biopatternsg/
│   │   ├── application/services/
│   │   │   ├── UnmatchedSynonymService.java                           # DELETE
│   │   │   └── impl/UnmatchedSynonymServiceImpl.java                  # DELETE
│   │   ├── domain/
│   │   │   ├── models/PipelineSynonym.java                            # DELETE
│   │   │   └── port/out/external_repositories/
│   │   │       └── KnowledgeBaseServiceRepository.java                # DELETE
│   │   └── infrastructure/
│   │       ├── adapters/out/external_repositories/
│   │       │   └── KnowledgeBaseServiceAdapter.java                   # DELETE
│   │       ├── clients/internal_clients/
│   │       │   └── KnowledgeBaseServiceHttpClient.java                # DELETE
│   │       ├── dtos/PipelineSynonymDTO.java                           # DELETE
│   │       └── internal_services/
│   │           ├── QueryKnowledgeBaseService.java                     # DELETE
│   │           └── impl/QueryKnowledgeBaseServiceImpl.java            # DELETE
│   └── resources/
│       └── application.properties                                     # REMOVE knowledge-base-service-api/mp-rest/url
└── test/
    └── java/com/biopatternsg/infrastructure/
        ├── adapters/out/external_repositories/
        │   └── KnowledgeBaseServiceAdapterTest.java                   # DELETE
        └── internal_services/impl/
            └── QueryKnowledgeBaseServiceImplTest.java                 # DELETE

README.md                                                              # UPDATE (remove KNOWLEDGE_BASE_SERVICE_URL & outbound KB refs)
.agents/
├── architecture.md                                                    # UPDATE (remove outbound KB client/adapter; keep RabbitMQ note)
├── architecture-rules.md                                              # UPDATE (remove knowledge-base-service & UnmatchedSynonymService)
└── use_cases/
    └── LaunchPipelineUseCase.md                                       # UPDATE (remove KnowledgeBaseServiceRepository / KB refs)
```

**Structure Decision**: Clean vertical-slice deletion across the existing single-module Hexagonal Architecture tree. No new packages or source files are added.

## Complexity Tracking

No Constitution Check violations. No complexity exceptions required.
