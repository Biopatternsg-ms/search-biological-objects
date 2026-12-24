# Data Model: Upsert Biological Objects from PubTator

**Feature**: `009-upsert-pubtator-objects`  
**Date**: 2026-12-23  
**Spec**: [spec.md](spec.md)

## 1. Domain Models (`com.biopatternsg.domain.models`)

### 1.1. `BiologicalObject` (Modified)
Existing core domain entity extended with `biotypes`.

| Field | Type | Validation / Normalization Rules | Notes |
|-------|------|----------------------------------|-------|
| *(existing fields)* | *(unchanged)* | Unchanged (`id`, `symbol`, `name`, `locusType`, `ensemblGeneId`, `hgncId`, `uniprotId`, `meshId`, `synonyms`, `geneOntology`, `geneFamilies`, `tissues`, `prevSymbol`, `identifiers`, `transcriptionFactor`) | Existing behavior preserved |
| `biotypes` | `List<String>` | Nullable on construction; mutated via `addBiotypes(Collection<String>)` which ignores `null`/blank entries, trims whitespace, normalizes to `UPPERCASE` (`Locale.ROOT`), and deduplicates case-insensitively | Persisted to MongoDB and exposed in `BiologicalObjectDetailDTO` |

**Domain Helper Method**:
- `addBiotypes(Collection<String> newBiotypes)`:
  - No-op if `newBiotypes == null || newBiotypes.isEmpty()`.
  - Initializes `this.biotypes` to a mutable `ArrayList<>()` if `null`, or copies into a new `ArrayList<>(this.biotypes)` if not an `ArrayList`.
  - For each entry: skip if `null` or `isBlank()`; compute `normalized = entry.trim().toUpperCase(Locale.ROOT)`; append only if no existing element matches `equalsIgnoreCase(normalized)`.

### 1.2. `PubtatorBiologicalObject` (New)
Immutable Java `record` representing a single PubTator-discovered biological entity input.

| Field | Type | Constraints |
|-------|------|-------------|
| `name` | `String` | Primary entity name used for case-insensitive synonym lookup and fallback symbol resolution; `null`/blank items are skipped during batch processing |
| `biotypes` | `List<String>` | Optional list of biological types (e.g., `["LIGAND"]`, `["PROTEIN"]`); may be `null` or empty |
| `synonyms` | `List<String>` | Optional list of entity synonyms; may be `null` or empty |

## 2. Persistence Model (`com.biopatternsg.infrastructure.mongo_db`)

### 2.1. `BiologicalObjectCollection` (Modified)
MongoDB collection `biologicalObjects` (`PanacheMongoEntity`).

| Field | Type | Mapping |
|-------|------|---------|
| *(existing fields)* | *(unchanged)* | Unchanged |
| `biotypes` | `List<String>` | Mapped bidirectionally in `BiologicalObjectMapper.toBiologicalObject(...)` and `BiologicalObjectMapper.toBiologicalObjectCollection(...)` with null safety |

### 2.2. Query Contract (`BiologicalObjectRepository` / `BiologicalObjectRepositoryDB`)
- `List<BiologicalObject> findBySynonymIgnoreCase(String synonym)`:
  - Matches documents in `biologicalObjects` where any element of `synonyms` matches `^<Pattern.quote(synonym.trim())>$` case-insensitively (`$options: "i"`).
  - Returns `List.of()` when `synonym` is `null` or blank.

## 3. Delivery DTOs (`com.biopatternsg.infrastructure.adapters.dtos`)

### 3.1. `PubtatorBiologicalObjectRequest` (New — Java `record`)
| Field | Type | Notes |
|-------|------|-------|
| `name` | `String` | Incoming PubTator primary name |
| `biotypes` | `List<String>` | Incoming PubTator biotypes |
| `synonyms` | `List<String>` | Incoming PubTator synonyms |

### 3.2. `PubtatorObjectsAcceptedResponse` (New — Java `record`)
| Field | Type | Notes |
|-------|------|-------|
| `message` | `String` | Confirmation message (e.g., `"PubTator biological objects processing started"`) |
| `totalObjects` | `int` | Total number of objects received in the batch (`0` for empty/null payloads) |

### 3.3. `BiologicalObjectDetailDTO` (Modified — Java `record`)
| Field | Type | Notes |
|-------|------|-------|
| *(existing fields)* | *(unchanged)* | Unchanged |
| `biotypes` | `List<String>` | Added and mapped in `BiologicalObjectDtoMapper.toDetailDto(...)`; `BiologicalObjectDTO` summary record remains unchanged |

## 4. State Transitions (Per-Item Upsert Lifecycle)

```text
Incoming PubtatorBiologicalObject
 ├── name is null or blank ──────────────────────► SKIPPED (log.warn)
 └── name is non-blank
      ├── findBySynonymIgnoreCase(name) returns matches
      │    └── For each match: addSynonyms(name + synonyms), addBiotypes(biotypes), update(match)
      │        └──► UPDATED (no external search, no ontology calls)
      └── findBySynonymIgnoreCase(name) returns empty
           └── BiologicalObjectSearchService.request(symbol = name)
                └── Merge addSynonyms(name + synonyms), addBiotypes(biotypes)
                     ├── resolved.id != null ────► update(resolved) ──► UPDATED (no ontology calls)
                     └── resolved.id == null ────► save(resolved) ───► CREATED
                                                    ├── buildGeneOntologyTree(saved.geneOntology) [isolated try/catch]
                                                    └── buildMeshOntologyTree(saved)              [isolated try/catch]
```
