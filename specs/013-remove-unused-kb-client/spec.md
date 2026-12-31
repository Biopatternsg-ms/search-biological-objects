# Feature Specification: Remove Unused Knowledge Base Service Outbound Client

**Feature Branch**: `013-remove-unused-kb-client`

**Created**: 2026-12-31

**Status**: Draft

**Input**: User description: "basado en /home/yacson/Proyectos/biopatternsg-ms/SDD/biological-objects/13-remove-unused-knowledge-base-client"

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Eliminate Orphaned Knowledge Base Outbound Integration & Synonym Flow (Priority: P1)

Maintainers and developers working on `search-biological-objects` need the unused outbound integration chain toward `knowledge-base-service` and the orphaned unmatched-synonym processing service removed so that dead code no longer inflates maintenance overhead or misrepresents the service's actual runtime dependencies.

**Why this priority**: The synonym-update workflow that previously consumed `knowledge-base-service` over synchronous requests was already reverted. Leaving 9 unused production files, their test files, and dead synonym transfer models in the repository creates confusion, dead configuration surface, and unnecessary maintenance burden.

**Independent Test**: Can be fully tested by confirming all orphaned outbound integration, synonym model, and unmatched-synonym service files and their exclusive tests are deleted, and that the service builds cleanly and passes all remaining unit and architectural compliance checks.

**Acceptance Scenarios**:

1. **Given** the reverted synonym-update pipeline step, **When** inspecting the service source and test trees, **Then** zero files or references remain for the orphaned `knowledge-base-service` outbound integration (`KnowledgeBaseServiceRepository`, `KnowledgeBaseServiceAdapter`, `QueryKnowledgeBaseService`, `KnowledgeBaseServiceHttpClient`), its synonym payload models (`PipelineSynonym`, `PipelineSynonymDTO`), or `UnmatchedSynonymService`.
2. **Given** the removal of those orphaned components, **When** the full build and automated test suite execute, **Then** compilation and 100% of remaining unit, architectural, and governance tests pass with zero failures or errors.

---

### User Story 2 - Remove Unnecessary Runtime Configuration Surface (Priority: P2)

Platform operators deploying `search-biological-objects` should not have to supply or reason about a `KNOWLEDGE_BASE_SERVICE_URL` configuration variable when the service makes zero outbound calls to `knowledge-base-service`.

**Why this priority**: Retaining dead environment variables and service endpoint configuration causes confusion during deployment, container setup, and incident troubleshooting.

**Independent Test**: Can be fully tested by inspecting application configuration files across profiles to confirm `KNOWLEDGE_BASE_SERVICE_URL` and `knowledge-base-service-api` endpoint settings are removed while all active service integrations and asynchronous queue settings remain intact.

**Acceptance Scenarios**:

1. **Given** the service runtime configuration, **When** inspecting active configuration properties, **Then** no `knowledge-base-service-api` endpoint URL or `KNOWLEDGE_BASE_SERVICE_URL` setting exists.
2. **Given** the active PubTator asynchronous ingestion and sibling service integrations (`config-and-control`, `ontologies`), **When** verifying runtime configuration and tests, **Then** the PubTator queue consumer settings (`pubtator-objects-in`, `exchange-pubtator-objects`, `pubtator-objects-queue`) and all active endpoints remain completely unchanged.

---

### User Story 3 - Align Documentation with Actual Service Topology (Priority: P3)

Developers, operators, and AI agents reading the service documentation need `README.md` and `.agents/` guides to reflect that `search-biological-objects` has no outbound synchronous dependency on `knowledge-base-service` and only interacts with `knowledge-base-service` asynchronously as a consumer on `pubtator-objects-queue`.

**Why this priority**: Stale architecture diagrams, environment variable tables, and use-case descriptions mislead operators into provisioning unnecessary variables and mislead contributors about inter-service coupling.

**Independent Test**: Can be fully tested by searching `README.md` and `.agents/` for `KNOWLEDGE_BASE_SERVICE_URL`, `KnowledgeBaseServiceRepository`, `KnowledgeBaseServiceAdapter`, `UnmatchedSynonymService`, or outbound calls to `knowledge-base-service`, verifying zero stale references remain while the PubTator queue consumer description is preserved and documentation governance checks pass.

**Acceptance Scenarios**:

1. **Given** an operator reading `README.md` to configure or deploy the service, **When** checking prerequisites, environment variables, and container run examples, **Then** `KNOWLEDGE_BASE_SERVICE_URL` and outbound `knowledge-base-service` dependencies are no longer listed.
2. **Given** `.agents/architecture.md`, `.agents/architecture-rules.md`, and `.agents/use_cases/LaunchPipelineUseCase.md`, **When** documentation is inspected and governance tests run, **Then** outbound `knowledge-base-service` integration references and `UnmatchedSynonymService` references are removed, the PubTator queue consumer reference is preserved, and documentation governance checks pass.

---

### Edge Cases

- **PubTator asynchronous consumer preserved:** Although `knowledge-base-service` publishes PubTator biological objects onto `exchange-pubtator-objects` / `pubtator-objects-queue`, `search-biological-objects` consumes from the message broker rather than calling `knowledge-base-service` directly; the consumer configuration, consumer code, and `ProcessPubtatorBiologicalObjectUseCase` MUST remain untouched.
- **Active sibling integrations preserved:** Outbound integrations toward `config-and-control`, `ontologies`, and all external biological data providers (UniProt, HGNC, UCSC/BLAT, TFBIND, JASPAR, PDBe, SRI Node Normalization, SRI Name Resolution) MUST remain completely unchanged.
- **Active inbound routes preserved:** All exposed service endpoints (including `BiologicalObjectController` routes) MUST remain unchanged.
- **Generic pagination records:** Generic pagination records (`PaginatedResult`, `PaginatedResultDTO`) are not listed among the files to delete and are left intact unless explicitly requested later.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: The service MUST remove all 9 orphaned production components of the retired outbound `knowledge-base-service` synonym lookup and unmatched-synonym workflow (`KnowledgeBaseServiceRepository`, `KnowledgeBaseServiceAdapter`, `QueryKnowledgeBaseService`, `QueryKnowledgeBaseServiceImpl`, `KnowledgeBaseServiceHttpClient`, `PipelineSynonym`, `PipelineSynonymDTO`, `UnmatchedSynonymService`, and `UnmatchedSynonymServiceImpl`).
- **FR-002**: The service MUST remove unit test files that exclusively target the deleted components (`KnowledgeBaseServiceAdapterTest`, `QueryKnowledgeBaseServiceImplTest`, and any test exclusively targeting `UnmatchedSynonymServiceImpl`).
- **FR-003**: The service MUST remove the `knowledge-base-service-api` endpoint configuration (`KNOWLEDGE_BASE_SERVICE_URL`) from runtime configuration files across all active profiles.
- **FR-004**: The service MUST preserve untouched all active PubTator queue consumer settings and logic (`pubtator-objects-in`, `exchange-pubtator-objects`, `pubtator-objects-queue`, `PubtatorObjectQueueConsumer`, `ProcessPubtatorBiologicalObjectUseCase`), all exposed inbound service endpoints, and all active integrations (`config-and-control`, `ontologies`, and external biological providers).
- **FR-005**: Project and architectural documentation (`README.md`, `.agents/architecture.md`, `.agents/architecture-rules.md`, and `.agents/use_cases/LaunchPipelineUseCase.md`) MUST be updated to remove stale references to `KNOWLEDGE_BASE_SERVICE_URL`, outbound `knowledge-base-service` integrations, and `UnmatchedSynonymService`, while preserving accurate documentation of the asynchronous PubTator queue consumer.
- **FR-006**: The service MUST compile cleanly and pass 100% of remaining unit, architectural layer, and documentation governance verification checks after the cleanup.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Zero references to `KnowledgeBaseServiceRepository`, `KnowledgeBaseServiceAdapter`, `QueryKnowledgeBaseService`, `KnowledgeBaseServiceHttpClient`, `PipelineSynonym`, `PipelineSynonymDTO`, `UnmatchedSynonymService`, or `KNOWLEDGE_BASE_SERVICE_URL` remain in production code, test code, `README.md`, or `.agents/`.
- **SC-002**: 100% of remaining automated tests (behavioral unit tests, architectural layer checks, and documentation governance checks) pass with zero failures and zero errors after cleanup.
- **SC-003**: 100% of PubTator asynchronous queue consumer settings and tests remain intact and passing with zero regressions.
- **SC-004**: Zero unintended modifications occur to active inbound routes or to `config-and-control` and `ontologies` integrations.

## Assumptions

- `REQ-SBO-CLEANUP-01` is coordinated with `REQ-KBS-CLEANUP-01` in `knowledge-base-service`; no active use case or service in `search-biological-objects` invokes `KnowledgeBaseServiceRepository` or `UnmatchedSynonymService`.
- Generic pagination records (`PaginatedResult`, `PaginatedResultDTO`) are intentionally kept out of deletion scope because `REQ-SBO-CLEANUP-01` explicitly enumerates the exact 9 production files to delete.
- The historical mention of `pubmed-integration` in `.specify/memory/constitution.md` is governed by `/speckit-constitution` and is not modified during feature cleanup.
- In `.agents/architecture.md`, the PubTator queue consumer note may still accurately describe that messages on `pubtator-objects-queue` originate from `knowledge-base-service` via RabbitMQ, as that documents the inbound asynchronous flow rather than an outbound synchronous call.
