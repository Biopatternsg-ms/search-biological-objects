# Feature Specification: Rename PubMed Integration to Knowledge Base Service

**Feature Branch**: `012-rename-knowledge-base-service`

**Created**: 2026-12-30

**Status**: Draft

**Input**: User description: "basado en /home/yacson/Proyectos/biopatternsg-ms/SDD/biological-objects/12-rename-pubmed-to-knowledge-base-service"

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Retrieve Pipeline Synonyms from the Renamed Knowledge Base Service (Priority: P1)

When the biological objects service queries the sibling knowledge base service for paginated pipeline synonyms, it MUST connect to the renamed `knowledge-base-service` endpoint using the updated service address and resource path so that pipeline synonym retrieval continues working without interruption after the coordinated ecosystem rename.

**Why this priority**: This is the core runtime integration affected by the rename. If the service address, configuration parameter, or resource path still points to the retired `pubmed-integration` identity, all synonym retrieval requests fail once `knowledge-base-service` is deployed.

**Independent Test**: Can be fully tested by configuring the service with the default or overridden `KNOWLEDGE_BASE_SERVICE_URL` setting and verifying that a paginated synonym lookup targets `/knowledge-base/synonyms/{pipelineId}` on `http://knowledge-base-service:8080` (or the configured URL) and returns the expected paginated synonym results.

**Acceptance Scenarios**:

1. **Given** no explicit override for `KNOWLEDGE_BASE_SERVICE_URL` is configured, **When** the service starts and requests synonyms for a given `pipelineId`, page, and page size, **Then** the request targets `http://knowledge-base-service:8080/knowledge-base/synonyms/{pipelineId}` and returns the paginated synonym results.
2. **Given** `KNOWLEDGE_BASE_SERVICE_URL` is configured to a custom environment URL (for example, a staging or local address), **When** the service requests synonyms for a pipeline, **Then** the request is sent to `<KNOWLEDGE_BASE_SERVICE_URL>/knowledge-base/synonyms/{pipelineId}`.
3. **Given** the legacy `PUBMED-INTEGRATION` environment variable or `/pubmed/synonyms/{pipelineId}` path is retired, **When** the service configuration is inspected, **Then** no legacy `pubmed-integration` endpoint URL, route path, or environment variable name is required or referenced.

---

### User Story 2 - Consistent Knowledge Base Naming Across Service Boundaries (Priority: P2)

Developers and maintainers inspecting or extending the biological objects service need all internal integration contracts, outbound boundary definitions, and automated tests to consistently use the `KnowledgeBaseService` naming rather than the obsolete `PubmedIntegration` name so that the codebase accurately reflects the BioPatternsG ecosystem topology.

**Why this priority**: Leaving mixed legacy (`PubmedIntegration*`) and new (`KnowledgeBaseService*`) names across domain boundaries, service wrappers, and adapters creates cognitive overhead, complicates future maintenance, and risks breaking architectural governance rules.

**Independent Test**: Can be fully tested by searching the main source and test trees for obsolete `pubmed-integration` / `PubmedIntegration` identifiers and running the full unit and architectural compliance verification suite.

**Acceptance Scenarios**:

1. **Given** the service source code and test suite, **When** searching for obsolete `pubmed-integration`, `PUBMED-INTEGRATION`, or `PubmedIntegration` references, **Then** zero obsolete internal-service references remain across main code and tests while preserving all external third-party schema fields (such as HGNC's `pubmed_id`).
2. **Given** the renamed outbound boundary and adapter components, **When** architectural and unit verification checks are executed, **Then** all layer isolation, naming conventions, and behavioral tests pass without errors.

---

### User Story 3 - Synchronized Operational & Architectural Documentation (Priority: P3)

Platform operators, developers, and AI agents consulting the service documentation need the project overview, deployment examples, environment variable reference, architecture guide, and use case documentation to reference `knowledge-base-service` and `KNOWLEDGE_BASE_SERVICE_URL` accurately so deployments and future changes do not rely on stale configuration instructions.

**Why this priority**: Outdated operational docs cause deployment misconfigurations (such as injecting the removed `PUBMED-INTEGRATION` variable) and fail documentation governance consistency expectations.

**Independent Test**: Can be fully tested by reviewing `README.md`, `.agents/` documentation, and governance verification checks to confirm zero stale references to `pubmed-integration` or `PUBMED-INTEGRATION` remain and all use-case catalog links remain valid.

**Acceptance Scenarios**:

1. **Given** a developer or operator reading `README.md` to configure a local or containerized deployment, **When** they follow the environment variable table and container run examples, **Then** they configure `KNOWLEDGE_BASE_SERVICE_URL` defaulting to `http://knowledge-base-service:8080`.
2. **Given** the architecture rules, architecture overview, and use case documents under `.agents/`, **When** documentation governance checks run and references are inspected, **Then** all integration descriptions refer to `knowledge-base-service` and governance checks pass with zero violations.

---

### Edge Cases

- **Unrelated external `pubmed_id` field:** External third-party biological data formats (specifically HGNC gene records exposing a `pubmed_id` publication identifier) refer to the public NCBI PubMed database—not the renamed internal microservice—and MUST NOT be renamed.
- **PubTator message consumption isolation:** Inbound PubTator queue consumption (`exchange-pubtator-objects` / `pubtator-objects-queue`) and its processing workflow MUST remain completely untouched by this rename.
- **Existing inbound routes unchanged:** All endpoints exposed by this service to external or sibling callers MUST retain their existing paths and response contracts.
- **Pagination parameters preserved:** Querying `/knowledge-base/synonyms/{pipelineId}` MUST continue preserving pagination parameters (`page`, `size`) and mapping the paginated synonym result identically to prior behavior.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: The service MUST target `http://knowledge-base-service:8080` as the default base address for the renamed sibling service and MUST allow overriding it through the `KNOWLEDGE_BASE_SERVICE_URL` environment variable.
- **FR-002**: The service MUST query pipeline synonyms using the resource path `/knowledge-base/synonyms/{pipelineId}` while preserving existing pagination query parameters (`page`, `size`) and response mapping behavior.
- **FR-003**: All internal integration contracts, service wrappers, outbound ports, adapters, and configuration identifiers previously named for `pubmed-integration` / `PubmedIntegration` MUST be renamed consistently to `knowledge-base-service` / `KnowledgeBaseService` while preserving all architectural layer boundaries and naming conventions.
- **FR-004**: All unit tests covering the renamed integration components MUST be updated (or added where absent) to validate the updated contracts and path behavior.
- **FR-005**: Project and architectural documentation—including `README.md`, `.agents/architecture.md`, `.agents/architecture-rules.md`, and affected `.agents/use_cases/*.md` files—MUST be updated to reference `knowledge-base-service` and `KNOWLEDGE_BASE_SERVICE_URL` instead of `pubmed-integration` and `PUBMED-INTEGRATION`.
- **FR-006**: The rename MUST NOT modify the PubTator asynchronous queue configuration (`exchange-pubtator-objects`, `pubtator-objects-queue`, `pubtator-objects-in`), the PubTator processing use case, any inbound routes exposed by this service, or external third-party `pubmed_id` data fields.
- **FR-007**: All existing automated quality gates (compilation, unit tests, architectural layer validation, and documentation governance validation) MUST pass with zero errors or violations after the rename.

### Key Entities *(include if feature involves data)*

- **Knowledge Base Service Integration**: The outbound connection to the renamed sibling microservice responsible for providing paginated pipeline synonym data (`/knowledge-base/synonyms/{pipelineId}`).
- **Pipeline Synonym Page**: The paginated collection of pipeline synonyms (`items`, `totalItems`, `totalPages`, `currentPage`, `size`) retrieved from the knowledge base service for a given `pipelineId`.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 100% of pipeline synonym lookups target the `/knowledge-base/synonyms/{pipelineId}` endpoint on the configured `KNOWLEDGE_BASE_SERVICE_URL` (defaulting to `http://knowledge-base-service:8080`).
- **SC-002**: Zero stale references to `pubmed-integration`, `PUBMED-INTEGRATION`, or `PubmedIntegration*` remain across source code, tests, `README.md`, and `.agents/` documentation (excluding third-party NCBI `pubmed_id` metadata).
- **SC-003**: 100% of automated test suites—including behavioral unit tests, architectural compliance checks, and documentation governance checks—pass on the first run with zero failures and zero errors.
- **SC-004**: Zero unintended changes occur to PubTator queue consumption settings or to any existing inbound service endpoints.

## Assumptions

- This change is deployed in lockstep with `REQ-KBS-RENAME-01` in `knowledge-base-service`, so dual-path fallback to `/pubmed/synonyms/{pipelineId}` or legacy `PUBMED-INTEGRATION` environment variable fallback is not required.
- The response payload structure for paginated pipeline synonyms returned by `GET /knowledge-base/synonyms/{pipelineId}` remains identical to the previous `/pubmed/synonyms/{pipelineId}` contract.
- The `.specify/memory/constitution.md` reference to `pubmed-integration` in the non-normative Technology & Integration Constraints list may remain outside this feature scope or be updated separately via `/speckit-constitution`, as governance amendments follow their own versioning workflow.
- External third-party `pubmed_id` fields in HGNC DTOs represent NCBI PubMed article identifiers and are intentionally retained untouched.
