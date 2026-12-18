# Feature Specification: Biological Object Resolution Refactoring (Chain of Responsibility & `local_*` Naming)

**Feature Branch**: `007-biological-object-chain-refactoring`

**Created**: 2026-12-18

**Status**: Draft

**Input**: User description: "/speckit-specify basado en /home/yacson/Proyectos/biopatternsg-ms/SDD/biological-objects/07-biological-object-chain-of-responsibility-refactoring"

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Unified Stateless Chain for Biological Object Resolution (Priority: P1) 🎯 MVP

As a consumer of biological object search capabilities and a service maintainer,
I want all biological object lookups to flow through a single, stateless, priority-ordered Chain of Responsibility instead of overlapping Strategy and mutable-chain implementations,
So that resolution behavior is thread-safe, predictable under concurrent requests, free of redundant wiring, and compliant with service architecture and clean-code standards.

**Why this priority**: Eliminating mutable shared state on singleton resolution handlers and removing the duplicate Strategy indirection directly addresses concurrency safety, architectural compliance, and maintainability for the core lookup pipeline.

**Independent Test**: Can be independently tested by invoking full biological object resolution with combinations of identifiers (UniProt ID, HGNC ID, Symbol) and verifying that handlers execute in deterministic priority order (local UniProt → local HGNC → local Symbol → external UniProt → external HGNC → external Symbol → centralized fallback) with zero mutable chain links.

**Acceptance Scenarios**:

1. **Given** a valid biological object search configuration with identifiers matching a locally stored record, **When** full resolution is requested, **Then** the first matching local handler resolves and returns the biological object in priority order (local UniProt → local HGNC → local Symbol) without invoking external sources.
2. **Given** a valid biological object search configuration with no local match but a match in an external source, **When** full resolution is requested, **Then** the chain proceeds through external handlers in priority order (external UniProt → external HGNC → external Symbol) and returns the first resolved biological object.
3. **Given** a valid biological object search configuration where no local or external handler finds a match, **When** full resolution is requested, **Then** the orchestrator itself returns a fallback biological object containing the requested symbol rather than relying on the final handler to construct it.
4. **Given** a null search configuration, **When** full resolution is requested, **Then** the service rejects the request with a bad-request business error.

---

### User Story 2 - Local-Only Lookup by Type & Value with `local_*` Naming (Priority: P1)

As an API client querying stored biological objects by type and identifier value,
I want local-only lookups to use clear `local_*` naming (`local_uniprot`, `local_hgnc`, `local_symbol`) while continuing to accept standard type identifiers (`uniprot`, `hgnc`, `symbol`) strictly against the local store,
So that domain terminology accurately reflects globally shared biological objects and local-only queries never trigger external network calls or synthetic fallback objects.

**Why this priority**: Biological objects are shared globally rather than scoped per user; keeping outdated `user_*` names misleads developers and consumers, and preserving strict local-only behavior for direct search-by-type endpoints prevents unintended external API latency and false-positive fallback responses.

**Independent Test**: Can be independently tested by calling lookup-by-type-and-value for all six valid type identifiers (`local_uniprot`, `local_hgnc`, `local_symbol`, `uniprot`, `hgnc`, `symbol`) and invalid/null types, verifying that only local handlers run, misses return empty/null without fallback, and invalid types fail with a 400 business error.

**Acceptance Scenarios**:

1. **Given** a valid type identifier (`local_uniprot`, `local_hgnc`, `local_symbol`, `uniprot`, `hgnc`, or `symbol`) and a value present in the local store, **When** a lookup by type and value is requested, **Then** the chain executes strictly in local-only scope and returns the matching stored biological object without calling external sources.
2. **Given** a valid type identifier and a value absent from the local store, **When** a lookup by type and value is requested, **Then** the chain executes strictly in local-only scope, makes zero external calls, and returns no object (`null`) without producing an empty-symbol fallback.
3. **Given** a null, blank, or unsupported type identifier, **When** a lookup by type and value is requested, **Then** the service rejects the request with a 400 bad-request business error.

---

### User Story 3 - Consistent External Enrichment & Null-Safe Error Handling (Priority: P2)

As a downstream consumer relying on enriched biological object metadata,
I want external HGNC, UniProt, and Gene Ontology enrichment logic to be consolidated in a single shared component with consistent null-safety, logging, and complete field population,
So that missing external records never cause unhandled null-pointer crashes and all lookup paths produce equally complete biological objects (including gene families).

**Why this priority**: Fixing active runtime defects (null-pointer exceptions on missing HGNC records, omitted `geneFamilies` during UniProt resolution, unguarded blank symbols, and silent exception swallowing) directly improves production stability and data fidelity.

**Independent Test**: Can be independently tested by simulating missing external HGNC/UniProt responses, external repository exceptions, and successful UniProt-plus-HGNC responses, confirming zero unhandled exceptions, structured error logging, and populated `geneFamilies`.

**Acceptance Scenarios**:

1. **Given** an external HGNC or Symbol lookup where the external HGNC source returns no record (`null`), **When** resolution runs, **Then** the handler returns no match gracefully instead of throwing a null-pointer exception, allowing the chain to continue to the next handler or fallback.
2. **Given** an external UniProt lookup where corresponding HGNC metadata includes gene families, **When** enrichment completes, **Then** the resulting biological object includes populated gene families matching the richness of HGNC and Symbol lookups.
3. **Given** a search configuration with null or blank identifier fields (`uniprotId`, `hgncId`, or `symbol`), **When** each handler evaluates the configuration, **Then** the handler safely skips execution and returns no match without calling external sources.
4. **Given** an unexpected error thrown by an external source during symbol, HGNC, or UniProt lookup, **When** resolution runs, **Then** the failure is logged consistently and the chain continues gracefully to subsequent handlers or fallback without aborting the entire request.

---

### User Story 4 - Automated Test Coverage & Synchronized Architecture Documentation (Priority: P3)

As a maintainer and reviewer of the service,
I want comprehensive automated unit tests covering the entire resolution chain and synchronized architectural/use-case documentation reflecting the unified chain and `local_*` terminology,
So that regressions in priority order, scope isolation, or enrichment are caught immediately and documentation stays accurate.

**Why this priority**: The resolution package previously had zero unit tests, and removing the Strategy context while renaming `user_*` handlers requires keeping use-case and architecture documentation aligned with governance checks.

**Independent Test**: Can be independently verified by running the new unit test suite alongside the existing architectural and documentation governance test suites and confirming all pass with zero violations.

**Acceptance Scenarios**:

1. **Given** the refactored resolution package, **When** the automated unit test suite runs, **Then** all priority-order paths, local-only scope isolation paths, invalid-type errors, null external responses, gene-family enrichment, and mid-chain exception resilience scenarios pass.
2. **Given** the updated use-case and architecture documentation, **When** architectural and documentation governance checks run, **Then** zero violations are reported and all references reflect the unified chain and `local_*` naming with no obsolete Strategy context references.

---

### Edge Cases

- **Null search configuration**: Requesting full resolution with a `null` configuration MUST fail fast with a bad-request business error rather than throwing a null-pointer exception.
- **Invalid or null type in type-and-value lookup**: Passing `null`, empty string, or an unrecognized type (including legacy `user_*` identifiers) MUST fail with a 400 bad-request business error.
- **Blank or whitespace-only identifier values**: Passing blank values for `uniprotId`, `hgncId`, or `symbol` MUST be skipped safely by handlers without issuing unnecessary local or external queries.
- **Null external responses**: When either the external HGNC source or external UniProt source returns `null`, the handler MUST return empty and allow the chain to proceed cleanly.
- **Mid-chain external failures**: When an external lookup throws an unexpected runtime exception, the handler MUST log the error and return empty so remaining handlers or the centralized fallback can still complete the request.
- **Concurrent requests**: Because resolution handlers are shared singleton components, concurrent requests with different scopes (`ALL` vs. `LOCAL_ONLY`) and configurations MUST NOT interfere with each other's execution order or state.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: System MUST rename all local lookup handlers from `user_*` naming to `local_*` naming (`BiologicalObjectByLocalUniprotId`, `BiologicalObjectByLocalHgncId`, `BiologicalObjectByLocalSymbol`) and remove all legacy `BiologicalObjectByUser*` classes.
- **FR-002**: System MUST update the biological object lookup type enumeration so local types use `local_uniprot`, `local_hgnc`, and `local_symbol` while retaining external types `uniprot`, `hgnc`, and `symbol`, and MUST provide safe lookup semantics without returning unguarded nulls or misnamed internal variables.
- **FR-003**: System MUST remove the redundant Strategy abstraction (`BuildBiologicalObjectStrategy` and `BiologicalObjectContext`) and replace the mutable `ChainResponsibility` contract (`setNext`/`getNext`) with a stateless, priority-ordered handler contract supporting scope filtering (`ALL` vs. `LOCAL_ONLY`).
- **FR-004**: System MUST unify biological object resolution inside `BiologicalObjectSearch` implementing only `BiologicalObjectSearchService`, accepting ordered handlers cleanly within the service's maximum 3-parameter constructor limit, with zero mutable chain state on shared handlers.
- **FR-005**: System MUST execute full resolution (`request`) in strict priority order (`LocalUniprot` → `LocalHgnc` → `LocalSymbol` → `ExternalUniprot` → `ExternalHgnc` → `ExternalSymbol`), reject `null` configurations with a bad-request business error, and centrally return a symbol-only fallback biological object only when every handler returns no match.
- **FR-006**: System MUST support local-only lookup (`findByTypeAndValue`) that validates the type against the supported lookup enumeration (throwing a 400 bad-request business error for `null` or unsupported types), maps all six valid types to their corresponding identifier field, executes strictly in `LOCAL_ONLY` scope (never calling external sources), and returns `null` when absent without triggering the symbol-only fallback.
- **FR-007**: System MUST consolidate duplicated external enrichment logic (HGNC formatting, UniProt enrichment, HGNC enrichment, and Gene Ontology code mapping) into a single shared package-private helper used by all external resolution handlers.
- **FR-008**: System MUST guard against `null` responses from external HGNC and UniProt sources across all external handlers so missing external records return no match cleanly instead of throwing `NullPointerException`.
- **FR-009**: System MUST populate `geneFamilies` on biological objects enriched during external UniProt resolution whenever HGNC metadata is available, matching the enrichment completeness of HGNC and Symbol resolution.
- **FR-010**: System MUST validate non-null and non-blank identifier inputs (`uniprotId`, `hgncId`, `symbol`) in every handler and log caught external exceptions consistently across all external handlers instead of swallowing them silently.
- **FR-011**: System MUST include automated unit tests verifying resolution priority order, `LOCAL_ONLY` scope isolation and validation for all valid/invalid types, `null` external source handling, `geneFamilies` enrichment on UniProt resolution, and mid-chain exception resilience.
- **FR-012**: System MUST update use-case documentation (`FindBiologicalObjectUseCase.md`) and architecture documentation (`architecture.md` Sections 3 and 5) to remove references to the deleted Strategy context and document the unified Chain of Responsibility and `local_*` types.

### Key Entities *(include if feature involves data)*

- **Biological Object Search Configuration**: Input specification carrying optional lookup identifiers (`uniprotId`, `hgncId`, `symbol`) used to resolve a biological object.
- **Biological Object Lookup Type**: Enumeration of supported search types covering local identifiers (`local_uniprot`, `local_hgnc`, `local_symbol`) and external identifiers (`uniprot`, `hgnc`, `symbol`).
- **Search Scope**: Execution mode controlling whether a lookup traverses all handlers (`ALL`) or strictly local store handlers (`LOCAL_ONLY`).
- **Stateless Resolution Handler**: Self-contained, ordered unit of lookup responsibility that declares its priority order, supported scope(s), and attempts to resolve a biological object from a configuration without mutable links to other handlers.
- **Biological Object**: Core domain entity enriched with identifiers, metadata, Gene Ontology codes, and gene families returned by resolution.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 100% of biological object resolution requests flow through a single unified, stateless chain with zero redundant Strategy interfaces/contexts and zero mutable next-handler fields.
- **SC-002**: 100% of local-only lookup-by-type requests across all 6 valid type identifiers perform zero external source calls and return no fallback object when absent, while 100% of invalid or null type requests return a 400 business error.
- **SC-003**: 0 unhandled null-pointer exceptions occur when external HGNC or UniProt sources return missing data or when identifier inputs are null or blank.
- **SC-004**: 100% of external resolution paths (UniProt, HGNC, and Symbol) populate `geneFamilies` consistently when HGNC metadata is present, with zero duplicated enrichment methods across handlers.
- **SC-005**: 100% of automated unit tests for the resolution chain, full compilation, and all architectural and documentation governance checks pass with 0 violations.

## Assumptions

- Local biological objects are already stored globally in the persistence layer without per-user filtering, so renaming `user_*` to `local_*` aligns the application layer with existing persistence behavior.
- Existing persistence schemas, repository query contracts, and external HTTP client adapters are out of scope and remain unchanged.
- Callers of `findByTypeAndValue` using legacy `user_*` type strings are no longer supported once replaced by `local_*`; standard `uniprot`, `hgnc`, and `symbol` type strings remain supported for local-only lookups.
- The service's existing architectural and documentation governance checks remain the authoritative validation gates for layer isolation, naming conventions, and documentation completeness.
