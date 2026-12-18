# Data Model: Biological Object Enrichment via SRI Node Normalization & Name Resolution

**Feature**: `008-node-normalization-enrichment`  
**Date**: 2026-12-18  
**Spec**: [spec.md](spec.md)

## 1. Domain Model Updates (`com.biopatternsg.domain.models`)

### `BiologicalObject` (Updated)
- **New Field**: `private List<String> identifiers;`
  - Stores deduplicated, non-blank equivalent CURIE strings (e.g., `["NCBIGene:1581", "ENSEMBL:ENSG00000167910", "HGNC:2651", "UniProtKB:P22680"]`).
- **New Helper Method**: `public void addIdentifiers(Collection<String> newIdentifiers)`
  - Null-safe: returns immediately if `newIdentifiers == null || newIdentifiers.isEmpty()`.
  - Initializes `this.identifiers` as a mutable `ArrayList` if `null` or immutable.
  - Trims/filters `null` and blank entries; appends only entries not already present (preserving order).

### `NormalizedNodeResult` (New — `domain.models.external_entities`)
Pure Java `record` (zero framework annotations, implicit `toString()`):
```java
public record NormalizedNodeResult(
        String canonicalId,
        String label,
        List<String> identifiers
)
```
- `identifiers`: Non-null immutable list (`List.copyOf` / `List.of()`) of deduplicated, non-blank CURIE strings.

### `NameResolutionResult` (New — `domain.models.external_entities`)
Pure Java `record` (zero framework annotations, implicit `toString()`):
```java
public record NameResolutionResult(
        String curie,
        String label,
        Set<String> synonyms
)
```
- `synonyms`: Non-null immutable set (`Set.copyOf` / `Set.of()`) of non-blank synonym strings.

## 2. Persistence & Delivery DTO Updates

### `BiologicalObjectCollection` (`infrastructure.mongo_db.collections`)
- **New Field**: `private List<String> identifiers;`
- Mapped bidirectionally in `BiologicalObjectMapper.toBiologicalObject(...)` and `BiologicalObjectMapper.toBiologicalObjectCollection(...)` with null safety.

### `BiologicalObjectDetailDTO` (`infrastructure.adapters.dtos`)
- **New Record Component**: `List<String> identifiers`
- Mapped in `BiologicalObjectDtoMapper.toDetailDto(BiologicalObject)`.
- `BiologicalObjectDTO` (summary DTO) remains **unchanged**.

## 3. Infrastructure Client DTOs (`infrastructure.clients.model.*`)

### `infrastructure.clients.model.node_normalization`
- `NormalizedNodeDTO(@JsonProperty("id") NormalizedNodeIdDTO id, @JsonProperty("equivalent_identifiers") List<EquivalentIdentifierDTO> equivalentIdentifiers)`
- `NormalizedNodeIdDTO(String identifier, String label)`
- `EquivalentIdentifierDTO(String identifier, String label)`
- All annotated with `@JsonIgnoreProperties(ignoreUnknown = true)`.

### `infrastructure.clients.model.name_resolution`
- `NameResolutionItemDTO(String curie, String label, List<String> synonyms)`
- Annotated with `@JsonIgnoreProperties(ignoreUnknown = true)`.

## 4. Validation & Transformation Rules

1. **CURIE Formatting (Flow A)**:
   - `hgncId` non-blank → query `nodeNormalizationRepository.findNormalizedNode(hgncId)` directly.
   - `hgncId` blank & `uniprotId` non-blank → query with `uniprotId.startsWith("UniProtKB:") ? uniprotId : "UniProtKB:" + uniprotId`.
   - Both blank → skip Node Normalization.
2. **CURIE Extraction (Flow B)**:
   - `hgncId` = first identifier starting with `"HGNC:"` (keep prefix).
   - `uniprotId` = first identifier starting with `"UniProtKB:"` with `"UniProtKB:"` stripped (ignore if remainder is blank).
3. **Null / Empty External Responses**:
   - Node Normalization `{"<curie>": null}`, `null` map, or empty `equivalent_identifiers` → `Optional.empty()`.
   - Name Resolution `null` or empty `[]` → `Optional.empty()`.
4. **Deduplication & Ordering**:
   - `identifiers` preserve order of first appearance with zero duplicates and zero null/blank values.
   - `synonyms` merge via `BiologicalObject#addSynonyms` (case-insensitive deduplication).
