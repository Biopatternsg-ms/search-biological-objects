# Feature Specification: Upsert Biological Objects from PubTator

**Feature Branch**: `009-upsert-pubtator-objects`

**Created**: 2026-12-23

**Status**: Draft

**Input**: User description: "/speckit-specify basado en /home/yacson/Proyectos/biopatternsg-ms/SDD/biological-objects/Crear_objetos_pubtator"

## Clarifications

### Session 2026-12-23

- Q: When a submitted PubTator batch contains an item with a missing or blank `name` alongside valid items, how should the service handle the request? → A: Accept the batch immediately and skip any item with a missing or blank `name` during background processing with a warning log and `skipped` metric count.
- Q: When storing `biotypes` with case-insensitive deduplication, how should the casing of stored values be normalized? → A: Always normalize stored `biotypes` to UPPERCASE after trimming leading/trailing whitespace (e.g., `"protein"` is stored as `"PROTEIN"`).
- Q: When a caller submits an empty batch (`[]`), what response should the service return? → A: Return an immediate acceptance confirmation with `totalObjects: 0` and skip dispatching background processing.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Asynchronous Batch Ingestion & Local Deduplication of PubTator Entities (Priority: P1) 🎯 MVP

As a downstream literature-mining pipeline submitting batches of biological entities extracted from PubTator,
I want to submit a list of biological objects (each with a primary name, biotypes, and synonyms) and receive an immediate acceptance confirmation while the service updates matching local records in the background,
So that literature-mining workflows do not block on long-running enrichment and existing biological objects accumulate newly discovered synonyms and biotypes without creating duplicates.

**Why this priority**: Accepting PubTator batches asynchronously and deduplicating against the local catalog is the foundational entry point of the feature, preventing request timeouts and avoiding redundant external lookups for already-known entities.

**Independent Test**: Can be fully tested by submitting a batch of PubTator entities whose names match existing local biological objects (including with different letter casing), verifying an immediate acceptance confirmation with the submitted count, and confirming that the matched local records gain missing synonyms and biotypes without triggering external resolution or ontology rebuilds.

**Acceptance Scenarios**:

1. **Given** a valid batch of PubTator biological objects (e.g., `"CHOLESTEROL"` with biotype `"LIGAND"` and `"CYP11A1"` with biotype `"PROTEIN"`), **When** the caller submits the batch, **Then** the system immediately returns an asynchronous acceptance confirmation containing a confirmation message and the total number of objects accepted (`2`), and processes the batch in the background with the caller's request and session context preserved.
2. **Given** an existing biological object in the local catalog with a synonym `"cholesterol"`, **When** a PubTator batch submits an entity with name `"CHOLESTEROL"`, biotype `"LIGAND"`, and synonyms `["CHOLESTEROL", "Cholest-5-en-3-ol"]`, **Then** the system matches the existing record case-insensitively, adds any missing synonyms (including the incoming name) and biotypes without duplicates, persists the update, and does not invoke external resolution or ontology tree construction.
3. **Given** multiple existing local biological objects that share a case-insensitive synonym matching the incoming entity's name, **When** the batch processes that entity, **Then** each matched biological object is updated with any missing incoming synonyms and biotypes.

---

### User Story 2 - External Resolution, Duplicate Prevention & Ontology Enrichment for New Entities (Priority: P1)

As a downstream literature-mining pipeline submitting biological entities not yet matched by local synonyms,
I want the service to resolve each unmatched entity using the existing biological object resolution workflow, merge the incoming PubTator synonyms and biotypes, prevent duplicates if resolution discovers an already-persisted entity, and build Gene Ontology and MeSH trees for genuinely new entities,
So that newly discovered PubTator entities become richly enriched, ontology-linked biological objects in the catalog with zero duplicate records.

**Why this priority**: Enriching and persisting newly discovered entities—while guarding against duplicates discovered via canonical identifiers—delivers the core catalog-growth value of PubTator ingestion.

**Independent Test**: Can be fully tested by submitting two unmatched PubTator entities: one that resolves to a genuinely new biological object (verifying it is saved with merged synonyms/biotypes and triggers both Gene Ontology and MeSH tree builds) and one whose resolution resolves to an already-persisted local biological object (verifying it is updated in place without creating a duplicate or rebuilding ontologies).

**Acceptance Scenarios**:

1. **Given** a PubTator entity whose name has no case-insensitive local synonym match and resolves externally to a brand-new biological object, **When** background processing handles the entity, **Then** the system merges the incoming synonyms (including the entity name) and biotypes into the resolved object, saves it as a new catalog record, and triggers both Gene Ontology and MeSH ontology tree builds.
2. **Given** a PubTator entity whose name has no local synonym match, **When** external resolution resolves it to an already-persisted local biological object (e.g., matched via canonical symbol, HGNC ID, or UniProt ID), **Then** the system merges the incoming synonyms and biotypes into that existing object and updates it in place rather than creating a duplicate record, and does not trigger ontology tree rebuilds.

---

### User Story 3 - Biotype Support Across Storage & Detailed Views (Priority: P2)

As a consumer of detailed biological object information,
I want biological objects to store deduplicated, case-insensitive `biotypes` (such as `"LIGAND"` or `"PROTEIN"`) and expose them in detailed biological object views,
So that downstream applications can classify biological objects by their biological type without altering existing summary views or synonym-search contracts.

**Why this priority**: Storing and exposing `biotypes` makes the PubTator classification metadata durable and visible to consumers while preserving full backward compatibility for existing endpoints.

**Independent Test**: Can be fully tested by persisting a biological object with mixed-case, duplicate, null, and blank biotype values, then retrieving its detailed view to verify only deduplicated non-blank biotypes are stored and returned while summary views remain unchanged.

**Acceptance Scenarios**:

1. **Given** a biological object receiving biotypes `["protein", "PROTEIN", "", null, " ligand "]`, **When** biotypes are added and persisted, **Then** only deduplicated, trimmed, UPPERCASE non-blank values (`["PROTEIN", "LIGAND"]`) are stored.
2. **Given** a persisted biological object with `biotypes`, **When** a consumer retrieves its detailed biological object view, **Then** the `biotypes` list is included in the response, while summary views and existing synonym-search responses remain unchanged.

---

### User Story 4 - Batch Resilience, Sequential Deduplication & Operational Observability (Priority: P2)

As a service operator monitoring asynchronous PubTator ingestion batches,
I want batches to process items sequentially to prevent intra-batch duplicates, isolate per-item or ontology failures without aborting the remaining items, handle empty or malformed entries gracefully, and emit structured start/completion summary logs,
So that background ingestion is reliable, self-healing, and observable without requiring synchronous error responses.

**Why this priority**: Because ingestion runs asynchronously after returning an acceptance confirmation, fault isolation, intra-batch deduplication, and clear summary metrics are essential for operational reliability and troubleshooting.

**Independent Test**: Can be fully tested by submitting batches containing (a) duplicate entity names in the same batch, (b) blank or missing names alongside valid items, (c) an item that triggers an ontology service failure, and (d) an empty batch, verifying that valid items still complete, no duplicates are created, and start/completion logs report accurate received, created, updated, skipped, and failed counts.

**Acceptance Scenarios**:

1. **Given** a batch containing the same entity name twice (e.g., `"CHOLESTEROL"` appearing in two entries with different synonyms or biotypes), **When** the batch executes sequentially, **Then** the first entry creates or updates the biological object and the second entry matches that saved record by synonym and merges any remaining synonyms/biotypes without creating a duplicate.
2. **Given** a batch containing one item with a blank or null name and two valid items, **When** the batch executes, **Then** the invalid item is skipped with a warning log and counted as skipped, while the two valid items are processed normally.
3. **Given** a newly created biological object for which ontology tree construction fails due to an ontology service outage, **When** processing runs, **Then** the error is logged, the newly persisted biological object remains saved, and the remaining items in the batch continue processing normally.
4. **Given** an asynchronous batch run that finishes processing, **When** execution completes, **Then** structured logs record the batch start and completion summary including total received, created, updated, skipped, and failed counts.

---

### Edge Cases

- **Case-insensitive exact synonym matching with special characters**: PubTator names often arrive in uppercase and may contain hyphens, parentheses, or punctuation (e.g., `"CYTOCHROME P450SCC"`, `"TNF-ALPHA"`, `"IL-1(BETA)"`). Local synonym lookup MUST match the entire synonym case-insensitively while treating special characters literally (never matching partial substrings or failing due to unescaped pattern characters).
- **Empty or null batch submission**: Submitting an empty list (`[]`) or null payload MUST immediately return an acceptance confirmation with `totalObjects: 0` without throwing unhandled errors or dispatching background processing work.
- **Duplicate names within the same batch**: Sequential processing MUST ensure that a newly saved entity from earlier in the batch is visible to subsequent items in the same batch so no duplicate records are created.
- **External resolution returning an already-persisted object**: When local synonym lookup finds nothing, external resolution may still match an existing local record via symbol, HGNC ID, or UniProt ID; the system MUST detect that the returned object already has an identity and update it instead of saving a duplicate.
- **Null or blank values inside `synonyms` or `biotypes`**: Missing, empty, null, or duplicate entries inside incoming `synonyms` or `biotypes` lists MUST be ignored safely without errors or duplicate entries.
- **Single-item processing failure**: An unexpected error while resolving or saving one item MUST be caught and logged without aborting subsequent items in the batch or rolling back previously saved items.
- **Ontology service unavailability**: Failures when building Gene Ontology or MeSH trees MUST be caught and logged independently so they do not fail the persisted biological object or abort the rest of the batch.
- **Background session context availability**: Because background processing runs after the caller receives the acceptance confirmation, the caller's request and session context MUST be propagated so downstream ontology requests succeed with the caller's session context.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: System MUST extend biological objects with a `biotypes` collection and a null-safe addition behavior that ignores null or blank values, trims leading/trailing whitespace, normalizes values to UPPERCASE, and prevents case-insensitive duplicates.
- **FR-002**: System MUST persist `biotypes` with biological object records and expose `biotypes` in detailed biological object views, while keeping summary views and existing synonym-search responses unchanged.
- **FR-003**: System MUST provide an asynchronous batch ingestion entry point that accepts a list of PubTator biological object records (each containing a `name`, optional `biotypes`, and optional `synonyms`) and immediately returns an acceptance confirmation containing a status message and the total number of submitted objects; batches containing individual items with a missing or blank `name` MUST still be accepted immediately so valid items are processed while invalid items are skipped in the background (per FR-009).
- **FR-004**: System MUST dispatch batch processing asynchronously in the background while propagating the caller's request and session context so downstream service calls retain the caller's context after the acceptance response is returned.
- **FR-005**: System MUST support exact, case-insensitive lookup of local biological objects by synonym (safely handling special characters) so letter-casing differences alone never cause missed matches or duplicate records.
- **FR-006**: System MUST process items in a submitted batch sequentially; for each valid item whose `name` matches one or more existing local biological objects via case-insensitive synonym lookup, the system MUST merge any missing incoming `synonyms` (including `name`) and `biotypes` into each matched object and persist the updates without invoking external resolution or ontology tree builds.
- **FR-007**: System MUST, when no local synonym match exists for a valid item's `name`, invoke the existing biological object resolution workflow using `name` as the lookup symbol and merge the incoming `synonyms` (including `name`) and `biotypes` into the resolved biological object.
- **FR-008**: System MUST check whether the resolved biological object already exists in the local catalog before persisting:
  - If it already exists locally, the system MUST update the existing record without creating a duplicate and without triggering ontology tree builds.
  - If it is a brand-new record, the system MUST save it as a new record and trigger both Gene Ontology and MeSH ontology tree builds.
- **FR-009**: System MUST handle null or empty batch inputs gracefully by immediately returning an acceptance confirmation with `totalObjects: 0` without dispatching background processing, and MUST skip individual items with a null or blank `name` while logging a warning.
- **FR-010**: System MUST isolate errors during per-item processing and during Gene Ontology / MeSH ontology tree construction by logging the failure without rolling back already-persisted objects or aborting the remaining items in the batch.
- **FR-011**: System MUST emit structured start and completion logs for each asynchronous batch summarizing batch metrics: total received, created, updated, skipped, and failed.
- **FR-012**: System MUST update the service's use-case, architecture, and endpoint documentation to reflect the new PubTator batch ingestion capability in accordance with project governance rules.

### Key Entities *(include if feature involves data)*

- **Biological Object**: Core catalog entity representing a biological concept (e.g., protein, gene, ligand), extended with a deduplicated list of `biotypes` alongside its existing attributes (name, symbol, identifiers, synonyms, Gene Ontology, MeSH, etc.).
- **PubTator Biological Object Input**: Incoming entity record from a literature-mining batch containing a primary `name`, optional `biotypes`, and optional `synonyms`.
- **PubTator Batch Acceptance Confirmation**: Immediate response returned upon accepting a PubTator batch, containing a confirmation message and the total count of submitted objects.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 100% of valid PubTator batch submissions return an immediate acceptance confirmation with the exact count of submitted objects without waiting for external resolution or ontology tree builds to complete.
- **SC-002**: 100% of submitted entities matching an existing local synonym (regardless of letter casing) update the existing biological object(s) with missing synonyms and biotypes with 0 duplicate records created and 0 unnecessary external resolution or ontology calls.
- **SC-003**: 100% of submitted entities without a local synonym match are resolved, enriched with incoming synonyms and biotypes, and either persisted as new records with Gene Ontology and MeSH tree builds triggered (when new) or updated in place with 0 duplicates created (when resolution discovers an existing local record).
- **SC-004**: 100% of duplicate entity names appearing within the same batch result in a single persisted biological object record rather than duplicate entries.
- **SC-005**: 100% of partial-failure scenarios (blank item names, single-item processing errors, or ontology service outages) allow all remaining valid items in the batch to complete and produce structured completion logs with accurate received, created, updated, skipped, and failed counts.
- **SC-006**: 100% of detailed biological object views include persisted `biotypes` while existing summary views and synonym-search responses remain 100% backward-compatible.

## Assumptions

- PubTator entity extraction is performed upstream; integrating directly with the external PubTator service is out of scope.
- Existing biological object resolution (including symbol resolution and SRI Node Normalization / Name Resolution fallback) and ontology tree-building capabilities are already implemented and available in the service.
- Associating PubTator biological objects with mined-object pipeline levels is handled by separate pipeline orchestration flows and is out of scope.
- Modifying existing synonym-search response contracts or biological object summary views is out of scope.
- Backfilling `biotypes` for historical biological objects not submitted through this workflow is out of scope.
