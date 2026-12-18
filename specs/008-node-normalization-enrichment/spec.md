# Feature Specification: Biological Object Enrichment via SRI Node Normalization & Name Resolution

**Feature Branch**: `008-node-normalization-enrichment`

**Created**: 2026-12-18

**Status**: Draft

**Input**: User description: "/speckit-specify basado en /home/yacson/Proyectos/biopatternsg-ms/SDD/biological-objects/agregar_servicios_nodenormnalization"

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Cross-Database Equivalent Identifiers via Node Normalization (Priority: P1) 🎯 MVP

As a consumer of biological object details and downstream entity-linking pipelines,
I want every biological object resolved from external authorities (HGNC or UniProt) to be enriched with its full list of canonical cross-database equivalent CURIE identifiers (such as `NCBIGene`, `ENSEMBL`, `OMIM`, `UMLS`, `PR`, `NCIT`, `MESH`) and persisted/exposed in detailed biological object responses,
So that downstream services can interoperate reliably across biomedical vocabularies without performing separate identifier translations.

**Why this priority**: Standardized cross-database identifiers are the core data enrichment value of this feature and directly enhance all external lookup paths (HGNC ID, UniProt ID, and canonical Symbol) while remaining backward-compatible through graceful degradation.

**Independent Test**: Can be independently tested by resolving a biological object externally via HGNC ID, UniProt ID, or canonical Symbol when the Node Normalization source returns equivalent identifiers, verifying that deduplicated non-blank CURIEs are stored, mapped to detailed responses, and that Node Normalization misses or outages leave the resolved biological object intact.

**Acceptance Scenarios**:

1. **Given** an external biological object resolved with a non-blank `hgncId` (e.g., `HGNC:2651`), **When** enrichment completes, **Then** the service queries Node Normalization using that `hgncId` directly as the CURIE and stores the deduplicated, non-blank equivalent identifiers on the biological object.
2. **Given** an external biological object resolved without an `hgncId` but with a non-blank `uniprotId` (e.g., `P22680`), **When** enrichment completes, **Then** the service queries Node Normalization with the prefixed CURIE `UniProtKB:P22680` and stores the returned equivalent identifiers on the biological object.
3. **Given** a Node Normalization response with a `null` entry (unknown CURIE), empty equivalent identifiers, or a network/service failure, **When** enrichment runs, **Then** the failure is logged safely and the already-resolved biological object is returned intact without aborting the lookup.
4. **Given** a biological object enriched with `identifiers`, **When** it is persisted, retrieved, and returned as a detailed biological object view, **Then** its `identifiers` list is preserved end-to-end while summary views remain unchanged.

---

### User Story 2 - Semantic Fallback via Name Resolution for Unmatched Symbols (Priority: P1)

As a researcher or pipeline submitting gene aliases, protein names, or non-canonical symbols that are not directly recognized by HGNC,
I want symbol-based resolution to fall back to SRI Name Resolution, resolve canonical equivalent identifiers through Node Normalization, check for an existing local record before creating duplicates, and perform single-pass complementary HGNC/UniProt enrichment,
So that non-canonical symbols resolve to rich, authoritative biological objects rather than empty symbol-only skeletons.

**Why this priority**: High recall on aliases and protein names directly eliminates data loss in automated literature/pipeline runs where inputs frequently diverge from official HGNC symbols.

**Independent Test**: Can be independently tested by triggering symbol resolution for a non-canonical input where HGNC returns no match, verifying Name Resolution lookup (`limit=1`), Node Normalization on the returned CURIE, `HGNC:`/`UniProtKB:` extraction, local deduplication, single-pass complementary HGNC/UniProt enrichment without re-calling Node Normalization, synonym merging, and symbol-only fallback when Name Resolution finds nothing.

**Acceptance Scenarios**:

1. **Given** a symbol lookup where HGNC finds no match and Name Resolution returns a candidate with a non-blank CURIE and synonyms, **When** fallback resolution runs, **Then** the service queries Node Normalization with that CURIE, extracts the first `HGNC:` identifier (keeping the `HGNC:` prefix) and the first `UniProtKB:` identifier (stripping the `UniProtKB:` prefix), enriches via HGNC and/or UniProt in a single pass without calling Node Normalization a second time, merges Name Resolution synonyms (case-insensitive deduplication), and sets the normalized `identifiers`.
2. **Given** a Name Resolution match whose normalized `HGNC:` or `UniProtKB:` identifier already exists in the local store, **When** fallback resolution runs, **Then** the service reuses the existing local biological object and merges any newly discovered synonyms and identifiers instead of creating a duplicate entity.
3. **Given** a Name Resolution match whose normalized identifiers contain neither an `HGNC:` nor a `UniProtKB:` entry (or where complementary HGNC/UniProt lookups return no data), **When** fallback resolution runs, **Then** the service builds a biological object populated with the symbol, label/name, merged Name Resolution synonyms, and normalized `identifiers`.
4. **Given** a symbol lookup where HGNC finds no match and Name Resolution returns an empty list (`[]`) or fails with an error, **When** fallback resolution runs, **Then** the service gracefully falls back to the existing symbol-only biological object behavior without crashing.

---

### User Story 3 - Hexagonal Integration, Fault Tolerance & Operational Documentation (Priority: P2)

As a service maintainer and operator,
I want the SRI Node Normalization and Name Resolution integrations to be encapsulated behind clean domain ports, configurable external endpoints, fault-tolerant adapters, comprehensive unit tests, and updated service documentation,
So that architectural boundaries remain strictly enforced, external endpoints are configurable per environment, and regressions are caught automatically.

**Why this priority**: Maintaining strict layer isolation, externalized configuration, and thorough automated tests ensures long-term maintainability and compliance with the service's architectural governance gates.

**Independent Test**: Can be independently verified by running automated unit tests for both new integrations, CURIE formatting/stripping, enrichment workflows, fault tolerance, and the service's architectural and documentation governance test suites.

**Acceptance Scenarios**:

1. **Given** the new Node Normalization and Name Resolution integrations, **When** architectural and documentation governance checks execute, **Then** zero layer-isolation, naming-convention, mapper-purity, or documentation-governance violations occur.
2. **Given** environment-specific base URLs configured for Node Normalization and Name Resolution, **When** the service runs, **Then** both integrations resolve their endpoints from externalized configuration with documented defaults pointing to the SRI Translator services.

---

### Edge Cases

- **Unknown CURIE returning `{"<curie>": null}`**: Node Normalization returns HTTP `200 OK` with a `null` map value for unknown CURIEs; the adapter MUST handle `null` map entries and `null`/empty `equivalent_identifiers` without throwing `NullPointerException`.
- **Empty Name Resolution response (`[]`)**: When no entity matches the query string, Name Resolution returns an empty array; the adapter MUST return empty cleanly and allow the symbol-only fallback to execute.
- **Duplicate or blank CURIEs in external response**: Any `null`, blank, or duplicate identifiers in `equivalent_identifiers` MUST be filtered out while preserving deterministic order.
- **Prefix normalization consistency**: `hgncId` already carries `"HGNC:"` and MUST NOT be double-prefixed (`"HGNC:HGNC:..."`); `uniprotId` is stored without prefix and MUST be prefixed with `"UniProtKB:"` when querying Node Normalization and stripped of `"UniProtKB:"` when extracted from Node Normalization back into `uniprotId`.
- **Preventing redundant Node Normalization calls**: In the Name Resolution fallback flow (Flow B), Node Normalization MUST be called only once (using the resolved CURIE) and MUST NOT be called a second time after complementary HGNC/UniProt enrichment.
- **External API outages or timeouts**: Any network or HTTP error from Node Normalization or Name Resolution MUST be caught, logged safely (sanitizing input values), and degraded gracefully so main biological object resolution never crashes.
- **Local-only lookup preservation**: Direct local-only lookups (`findByTypeAndValue`) MUST continue to execute strictly against the local store and MUST NOT invoke Node Normalization or Name Resolution.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: System MUST extend `BiologicalObject` with a `List<String> identifiers` field storing deduplicated, non-blank equivalent CURIE strings and a null-safe `addIdentifiers(Collection<String> newIdentifiers)` helper that appends unique identifiers without duplicates or null-pointer errors.
- **FR-002**: System MUST persist and map `identifiers` bidirectionally in the biological object persistence entity and mapper with full null safety.
- **FR-003**: System MUST expose `List<String> identifiers` in the detailed biological object response representation (`BiologicalObjectDetailDTO`) and map it via `BiologicalObjectDtoMapper`, while leaving the summary representation (`BiologicalObjectDTO`) unchanged.
- **FR-004**: System MUST define pure domain outbound ports (`NodeNormalizationRepository` and `NameResolutionRepository`) and pure domain external entity models (`NormalizedNodeResult` and `NameResolutionResult`) free of delivery, persistence, or container framework dependencies.
- **FR-005**: System MUST implement fault-tolerant outbound adapters (`NodeNormalizationAdapter` and `NameResolutionAdapter`) and configurable external clients (`node-normalization-api` and `name-resolution-api`) that safely handle `null` map entries (`{"<curie>": null}`), empty arrays (`[]`), blank/duplicate CURIEs, and HTTP/network failures by logging safely and returning empty results.
- **FR-006**: System MUST enrich every externally resolved `BiologicalObject` (via HGNC ID, UniProt ID, or canonical Symbol) by calling Node Normalization once—passing `hgncId` directly when non-blank, or `"UniProtKB:" + uniprotId` otherwise—and populating `identifiers`, degrading gracefully if Node Normalization returns empty or fails.
- **FR-007**: System MUST extend symbol resolution (`BiologicalObjectBySymbol`) so that when HGNC returns no match or fails, it queries Name Resolution (`limit=1`) and, if a non-blank `curie` is returned, queries Node Normalization with that `curie` to collect `identifiers`.
- **FR-008**: System MUST inspect Node Normalization `identifiers` during Name Resolution fallback to extract the first `"HGNC:"` CURIE (keeping the `"HGNC:"` prefix as `hgncId`) and the first `"UniProtKB:"` CURIE (stripping `"UniProtKB:"` to obtain `uniprotId`).
- **FR-009**: System MUST perform a local deduplication check (`findByHgncId` / `findByUniprotId`) when `hgncId` or `uniprotId` is discovered during Name Resolution fallback; if a matching local record exists, the service MUST return it with newly discovered synonyms and identifiers merged rather than creating a duplicate record.
- **FR-010**: System MUST perform single-pass complementary HGNC and/or UniProt enrichment when no local duplicate exists during Name Resolution fallback, construct a baseline object using symbol and Name Resolution `label` if neither HGNC nor UniProt returns data, merge Name Resolution `synonyms` (case-insensitive deduplication), set `identifiers`, and MUST NOT invoke Node Normalization a second time.
- **FR-011**: System MUST fall back to the existing symbol-only biological object behavior when Name Resolution returns empty (`[]`) or fails.
- **FR-012**: System MUST externalize the base URLs for `node-normalization-api` and `name-resolution-api` with SRI defaults in configuration and document both integrations in `README.md` and `.agents/architecture.md` (Section 7).
- **FR-013**: System MUST include automated unit tests covering both adapters, CURIE prefix formatting/stripping, `null`/empty external responses, Flow A and Flow B enrichment, local deduplication, single-pass non-recursive normalization, and fault tolerance, while passing all architectural and documentation governance checks.

### Key Entities *(include if feature involves data)*

- **Biological Object**: Core domain entity enriched with canonical cross-database equivalent CURIEs (`identifiers`) in addition to existing metadata (`symbol`, `name`, `hgncId`, `uniprotId`, `synonyms`, `geneOntology`, `geneFamilies`, etc.).
- **Normalized Node Result**: Pure domain representation of a Node Normalization lookup containing `canonicalId`, `label`, and deduplicated `identifiers` (list of CURIE strings).
- **Name Resolution Result**: Pure domain representation of a Name Resolution lookup containing `curie`, `label`, and `synonyms` (set of strings).

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 100% of external biological object resolutions via HGNC ID, UniProt ID, or canonical Symbol populate `identifiers` whenever Node Normalization returns equivalent identifiers, and 100% preserve the resolved biological object intact when Node Normalization returns empty or fails.
- **SC-002**: 100% of unmatched symbol lookups that match in Name Resolution resolve to an enriched biological object with normalized `identifiers`, merged synonyms, and complementary HGNC/UniProt metadata in at most 1 Node Normalization call per resolution.
- **SC-003**: 0 unhandled null-pointer or client exceptions occur across all edge cases (`{"<curie>": null}`, empty `[]` responses, blank CURIEs, or external service outages).
- **SC-004**: 100% of detailed biological object responses expose `identifiers` while 100% of local-only lookup endpoints remain isolated from external calls.
- **SC-005**: 100% of new unit tests, existing regression tests, compilation, and architectural/documentation governance checks pass with 0 violations.

## Assumptions

- `REQ-BO-ARCH-07` (stateless Chain of Responsibility with `ExternalBiologicalObjectEnricher` and `LOCAL_ONLY` scope) is already implemented on the codebase and serves as the foundation for integrating Flow A and Flow B cleanly.
- Backfilling `identifiers` on already-persisted historical biological objects is out of scope and will be handled separately if needed.
- Adding a new endpoint to query biological objects directly by arbitrary CURIEs inside `identifiers` is out of scope.
- Summary biological object responses (`BiologicalObjectDTO`) remain unchanged unless explicitly requested by downstream consumers.
