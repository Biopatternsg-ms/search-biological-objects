# Phase 0 Research: Remove Unused Knowledge Base Service Outbound Client

**Feature**: `013-remove-unused-kb-client`  
**Date**: 2026-12-31

## Research Findings & Decisions

### 1. Dead Code Verification Across `src/main` and `src/test`
- **Decision**: Confirm and remove all 9 production files and 2 unit test files listed in `REQ-SBO-CLEANUP-01`:
  - `KnowledgeBaseServiceRepository.java`, `KnowledgeBaseServiceAdapter.java`, `QueryKnowledgeBaseService.java`, `QueryKnowledgeBaseServiceImpl.java`, `KnowledgeBaseServiceHttpClient.java`
  - `PipelineSynonym.java`, `PipelineSynonymDTO.java`
  - `UnmatchedSynonymService.java`, `UnmatchedSynonymServiceImpl.java`
  - `KnowledgeBaseServiceAdapterTest.java`, `QueryKnowledgeBaseServiceImplTest.java`
- **Rationale**: Repository-wide grep confirmed zero callers of `KnowledgeBaseServiceRepository`, `UnmatchedSynonymService`, `PipelineSynonym`, or `PipelineSynonymDTO` outside this self-contained vertical slice. No test file targets `UnmatchedSynonymServiceImpl`.
- **Alternatives considered**: Keeping `KnowledgeBaseServiceRepository` as a stub for future use — rejected per YAGNI and `REQ-SBO-CLEANUP-01`, as inter-service communication now flows exclusively via RabbitMQ (`pubtator-objects-queue`).

### 2. Retention of Generic Pagination Records
- **Decision**: Keep `com.biopatternsg.domain.models.PaginatedResult` and `com.biopatternsg.infrastructure.dtos.PaginatedResultDTO` untouched.
- **Rationale**: They are generic reusable pagination records not included in the explicit deletion list of `REQ-SBO-CLEANUP-01`, and retaining them causes zero runtime overhead or ArchUnit violations.
- **Alternatives considered**: Deleting `PaginatedResult` and `PaginatedResultDTO` — deferred as out of explicit requirement scope.

### 3. Documentation & Governance Alignment
- **Decision**:
  - Update `README.md` to remove `KNOWLEDGE_BASE_SERVICE_URL` from the environment variable table, Docker run snippet, and outbound service descriptions.
  - Update `.agents/architecture.md` to remove `KnowledgeBaseServiceAdapter`, `KnowledgeBaseService` wrapper, and `knowledge-base-service-api` from the hexagonal diagram, package tree, and REST client list, while keeping the RabbitMQ consumer (`pubtator-objects-in`) note intact.
  - Update `.agents/architecture-rules.md` to remove `knowledge-base-service` from Section 5.2 and `UnmatchedSynonymService` from Sections 2.2 and 3.1.
  - Update `.agents/use_cases/LaunchPipelineUseCase.md` (in English) to remove `KnowledgeBaseServiceRepository` / `KnowledgeBase` / `knowledge-base-service` references.
- **Rationale**: Ensures zero stale references and keeps `DocumentationGovernanceTest` green.
- **Alternatives considered**: Removing the RabbitMQ consumer mention of `knowledge-base-service` in `.agents/architecture.md` — rejected because `REQ-SBO-CLEANUP-01` explicitly specifies keeping the RabbitMQ `pubtator-objects-in` consumer note intact.
