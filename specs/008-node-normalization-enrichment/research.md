# Research: Biological Object Enrichment via SRI Node Normalization & Name Resolution

**Feature**: `008-node-normalization-enrichment`  
**Date**: 2026-12-18  
**Spec**: [spec.md](spec.md)

## Research Decisions

### 1. Hexagonal Decomposition & 3-Parameter Limit Compliance

- **Decision**: Keep `ExternalBiologicalObjectEnricher` at exactly 3 constructor dependencies (`HGNCRepository`, `UniprotRepository`, `NodeNormalizationRepository`), introduce a package-private `@ApplicationScoped` `NameResolutionFallbackResolver` with 3 constructor dependencies (`NameResolutionRepository`, `BiologicalObjectRepository`, `ExternalBiologicalObjectEnricher`), and keep `BiologicalObjectBySymbol` at 3 constructor dependencies (`HGNCRepository`, `ExternalBiologicalObjectEnricher`, `NameResolutionFallbackResolver`).
- **Rationale**:
  - Strictly satisfies Constitution Principle IV (maximum 3 parameters per constructor/method across Use Cases, Application Services, and Adapters).
  - Cleanly separates **Flow A** (standard HGNC/UniProt enrichment + single Node Normalization call inside `ExternalBiologicalObjectEnricher`) from **Flow B** (Name Resolution fallback, CURIE extraction, local deduplication, single-pass complementary HGNC/UniProt enrichment without recursive Node Normalization, and synonym/identifier merging inside `NameResolutionFallbackResolver`).
  - Avoids bloating `BiologicalObjectBySymbol` with 4+ dependencies and makes each flow independently unit-testable.
- **Alternatives Considered**:
  - *Injecting `NameResolutionRepository`, `NodeNormalizationRepository`, `BiologicalObjectRepository`, `HGNCRepository`, and `ExternalBiologicalObjectEnricher` directly into `BiologicalObjectBySymbol`*: Violates the max-3-parameters rule and mixes chain-handler dispatch with multi-step fallback orchestration.

### 2. MicroProfile REST Client & DTO Modeling for SRI APIs

- **Decision**: Create `NodeNormalizationHttpClient` (`@RegisterRestClient(configKey = "node-normalization-api")`) and `NameResolutionHttpClient` (`@RegisterRestClient(configKey = "name-resolution-api")`) under `com.biopatternsg.infrastructure.clients.external_clients`, backed by immutable Java `record` DTOs under `infrastructure.clients.model.node_normalization.*` and `infrastructure.clients.model.name_resolution.*` with `@JsonIgnoreProperties(ignoreUnknown = true)` and `@JsonProperty` for snake_case fields (`equivalent_identifiers`).
- **Rationale**:
  - Follows the exact MicroProfile REST Client convention used by `UniprotHttpClient`, `HgncHttpClient`, and `PdbeHttpClient`.
  - `@JsonIgnoreProperties(ignoreUnknown = true)` protects deserialization against optional or future SRI response fields (`highlighting`, `explain`, `debug`, `taxa`, `information_content`, etc.).
  - Java `record` DTOs automatically provide explicit `toString()`, immutability, and zero boilerplate (Constitution Principle IV).
  - For `NodeNormalizationHttpClient`, returning `Map<String, NormalizedNodeDTO>` cleanly models the dynamic top-level CURIE key (including `{"HGNC:9999999": null}` entries).
- **Alternatives Considered**:
  - *Parsing raw `JsonNode`*: More verbose and harder to maintain than strongly-typed Java records with Jackson annotations.

### 3. CURIE Prefix Normalization & Extraction Rules

- **Decision**:
  - When querying Node Normalization from `BiologicalObject`:
    - If `hgncId` is non-blank: pass `hgncId` as-is (already prefixed as `HGNC:<id>`).
    - Else if `uniprotId` is non-blank: pass `"UniProtKB:" + uniprotId` (or pass as-is if already prefixed with `"UniProtKB:"` as a defensive guard).
  - When extracting authoritative IDs from `NormalizedNodeResult.identifiers()` in Flow B:
    - First entry starting with `"HGNC:"` → keep full string as `hgncId`.
    - First entry starting with `"UniProtKB:"` → strip `"UniProtKB:"` prefix to obtain `uniprotId`.
- **Rationale**:
  - Matches exact persistence conventions in `BiologicalObjectCollection` (`hgncId` stores `"HGNC:2651"`, `uniprotId` stores `"P22680"`).
  - Prevents double-prefixing bugs (`"HGNC:HGNC:2651"` or `"UniProtKB:UniProtKB:P22680"`).
- **Alternatives Considered**:
  - *Always querying with UniProt first*: Rejected because `hgncId` is already canonical in HGNC-first lookups and `REQ-BO-FEAT-01` §3.3 explicitly specifies `hgncId` priority over `uniprotId`.

### 4. Local Deduplication & Single-Pass Non-Recursive Enrichment in Flow B

- **Decision**: Inside `NameResolutionFallbackResolver`:
  1. Call `NameResolutionRepository#lookupBySymbol(symbol)`. If empty, return `Optional.empty()` (letting `BiologicalObjectSearch` produce the centralized symbol-only fallback).
  2. Call `NodeNormalizationRepository#findNormalizedNode(curie)` once (if `curie` is non-blank).
  3. Extract `hgncId` (`HGNC:*`) and `uniprotId` (`UniProtKB:*` stripped) from returned `identifiers`.
  4. Check `BiologicalObjectRepository#findByHgncId(hgncId)` (if non-blank), else `findByUniprotId(uniprotId)` (if non-blank). If found locally, merge Name Resolution `synonyms` (`addSynonyms`) and Node Normalization `identifiers` (`addIdentifiers`) onto the existing local object and return it immediately.
  5. Otherwise, call `ExternalBiologicalObjectEnricher#enrichFromDiscoveredIds(hgncId, uniprotId)` (single pass: queries `HGNCRepository#findHgncIdInformation` if `hgncId` present, then `UniprotRepository#findInfo` if `uniprotId` from identifiers or HGNC response is present — **without** calling Node Normalization again).
  6. If neither HGNC nor UniProt returned data, create a baseline `BiologicalObject` with `symbol` (input symbol, or Name Resolution `label` if blank) and `name` (`label`).
  7. Merge Name Resolution `synonyms` via `addSynonyms(...)` and attach `identifiers` via `addIdentifiers(...)`.
- **Rationale**:
  - Prevents duplicate MongoDB documents when an alias resolves to an already-stored gene/protein.
  - Guarantees Node Normalization is invoked at most once per resolution.
  - Preserves graceful fallback to `BiologicalObject.builder().symbol(symbol).build()` in `BiologicalObjectSearch` whenever Name Resolution returns empty or fails.

### 5. Fault Tolerance & Log Sanitization in Outbound Adapters

- **Decision**: Both `NodeNormalizationAdapter` and `NameResolutionAdapter` catch `Exception` around REST client calls, sanitize user-controlled input before logging (stripping `\r`/`\n` to prevent log forging), log via `@Slf4j`, and return `Optional.empty()`. Static pure mappers (`NodeNormalizationMapper`, `NameResolutionMapper`) under `infrastructure.adapters.mappers` perform null-safe conversion and deduplication preserving insertion order (`LinkedHashSet` / `Stream#distinct`).
- **Rationale**:
  - Guarantees external SRI outages never break biological object lookups.
  - Static `public final` mappers with private constructors strictly satisfy `ArchitectureLayerTest.staticMappersShouldBeStatelessFinalUtilityClassesTest`.
