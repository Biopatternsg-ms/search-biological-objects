# Phase 0 Research: Rename PubMed Integration to Knowledge Base Service

**Feature**: `012-rename-knowledge-base-service`  
**Date**: 2026-12-30

## Research Findings & Decisions

### 1. REST Client Configuration & Environment Variable Naming
- **Decision**: Replace `pubmed-integration-api/mp-rest/url=${PUBMED-INTEGRATION:http://pubmed-integration:8080}` in `src/main/resources/application.properties` with:
  ```properties
  knowledge-base-service-api/mp-rest/url=${KNOWLEDGE_BASE_SERVICE_URL:http://knowledge-base-service:8080}
  ```
- **Rationale**: Matches `REQ-SBO-RENAME-01` and `REQ-KBS-RENAME-01` directly, switches to POSIX-friendly uppercase underscore environment variable style (`KNOWLEDGE_BASE_SERVICE_URL`, consistent with `NODE_NORMALIZATION_URL` and `NAME_RESOLUTION_URL`), and keeps zero stale `PUBMED-INTEGRATION` references.
- **Alternatives considered**: Keeping a dual fallback `${KNOWLEDGE_BASE_SERVICE_URL:${PUBMED-INTEGRATION:...}}` — rejected because `REQ-SBO-RENAME-01` explicitly mandates coordinated lockstep deployment and zero remaining `PUBMED-INTEGRATION` references in `src/main`.

### 2. Hexagonal Component Rename Map
- **Decision**: Rename all 5 integration types in place within their existing packages:
  1. `domain.port.out.external_repositories.PubmedIntegrationRepository` → `KnowledgeBaseServiceRepository`
  2. `infrastructure.clients.internal_clients.PubmedIntegrationHttpClient` → `KnowledgeBaseServiceHttpClient` (`configKey = "knowledge-base-service-api"`, `@Path("/knowledge-base/synonyms/{pipelineId}")`)
  3. `infrastructure.internal_services.QueryPubmedIntegration` → `QueryKnowledgeBaseService`
  4. `infrastructure.internal_services.impl.QueryPubmedIntegrationImpl` → `QueryKnowledgeBaseServiceImpl` (retaining `@ApplicationScoped` and `@Retry`)
  5. `infrastructure.adapters.out.external_repositories.PubmedIntegrationAdapter` → `KnowledgeBaseServiceAdapter` (retaining `*Adapter` suffix required by `ArchitectureLayerTest`)
- **Rationale**: Preserves Hexagonal layer boundaries, satisfies ArchUnit naming rules, and keeps the change surgical and predictable.
- **Alternatives considered**: Eliminating `QueryKnowledgeBaseService` wrapper layer — rejected as out of scope because `QueryConfigAndControl` and `QueryOntologies` follow the exact same wrapper pattern with `@Retry`.

### 3. Impact Audit on Callers & Unrelated `pubmed` Mentions
- **Decision**:
  - Verified via repository-wide search that no other Java classes in `src/main/java` currently inject `PubmedIntegrationRepository` directly beyond the 5 renamed integration classes.
  - Explicitly preserve `src/main/java/com/biopatternsg/infrastructure/external_services/dtos/hgnc/fetch/Docs.java` line 26 (`@JsonProperty("pubmed_id") List<Integer> pubmedId`), because it maps an external HGNC REST API JSON field referencing NCBI PubMed IDs, unrelated to the renamed microservice.
  - Explicitly preserve all RabbitMQ PubTator consumer configuration (`pubtator-objects-in`, `exchange-pubtator-objects`, `pubtator-objects-queue`) and `ProcessPubtatorBiologicalObjectUseCase`.
  - Keep `.specify/memory/constitution.md` untouched during feature implementation unless explicitly amended via `/speckit-constitution`.
- **Rationale**: Prevents accidental breakage of external HGNC deserialization and keeps PubTator queue consumption strictly out of scope per `REQ-SBO-RENAME-01`.
- **Alternatives considered**: Global blind find-and-replace of `pubmed` — rejected because it would corrupt HGNC's `pubmed_id` field and historical `specs/001`–`011` records.

### 4. Unit Testing & Contract Verification Strategy
- **Decision**: Add dedicated JUnit 5 + Mockito tests (`KnowledgeBaseServiceAdapterTest` and `QueryKnowledgeBaseServiceImplTest`) that verify:
  - `KnowledgeBaseServiceHttpClient` carries `@RegisterRestClient(configKey = "knowledge-base-service-api")` and `@GET @Path("/knowledge-base/synonyms/{pipelineId}")`.
  - `QueryKnowledgeBaseServiceImpl` delegates `getSynonyms(pipelineId, page, size)` to `KnowledgeBaseServiceHttpClient`.
  - `KnowledgeBaseServiceAdapter` maps `PaginatedResultDTO<PipelineSynonymDTO>` (including null/empty edge cases) to `PaginatedResult<PipelineSynonym>` cleanly without multi-line lambdas (`java-rules.md` §2.1).
- **Rationale**: Previously, `PubmedIntegrationAdapter` and `QueryPubmedIntegrationImpl` had zero unit test coverage; adding focused tests guarantees both runtime mapping correctness and MicroProfile REST Client contract compliance without needing a live `knowledge-base-service` instance.
- **Alternatives considered**: Running `@QuarkusTest` against a live sibling container — rejected for unit phase to keep `./mvnw test` fast, isolated, and deterministic in CI.
