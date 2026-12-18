# Data Model: Biological Object Resolution Refactoring

**Feature**: `007-biological-object-chain-refactoring`  
**Date**: 2026-12-18  
**Spec**: [spec.md](spec.md)

## Domain & Application Types

### 1. `BiologicalObjectEnum` (Refactored — `application.services.impl.biological_object_strategy`)

| Constant | Wire Value | Mapped `BiologicalObjectConfig` Field |
|---|---|---|
| `LOCAL_UNIPROT_ID` | `"local_uniprot"` | `uniprotId` |
| `LOCAL_HGNC_ID` | `"local_hgnc"` | `hgncId` |
| `LOCAL_SYMBOL` | `"local_symbol"` | `symbol` |
| `UNIPROT_ID` | `"uniprot"` | `uniprotId` |
| `HGNC_ID` | `"hgnc"` | `hgncId` |
| `SYMBOL` | `"symbol"` | `symbol` |

- **Lookup Method**: `public static Optional<BiologicalObjectEnum> getValue(String value)`
  - Returns `Optional.empty()` when `value` is `null` or does not match any constant's wire value (including removed `user_*` strings).

### 2. `BiologicalObjectSearchScope` (New — package-private enum)

| Constant | Eligible Handlers | Fallback Behavior on Miss |
|---|---|---|
| `ALL` | Local handlers (`10`, `20`, `30`) + External handlers (`40`, `50`, `60`) | Returns `BiologicalObject.builder().symbol(config.getSymbol()).build()` |
| `LOCAL_ONLY` | Local handlers (`10`, `20`, `30`) only | Returns `null` (zero external repository calls) |

### 3. `BiologicalObjectChainHandler` (New — package-private interface)

| Method | Signature | Description |
|---|---|---|
| `order` | `int order()` | Deterministic priority rank (lower executes first) |
| `supports` | `boolean supports(BiologicalObjectSearchScope scope)` | Whether this handler participates in the requested scope |
| `handle` | `Optional<BiologicalObject> handle(BiologicalObjectConfig config)` | Attempts resolution; returns `Optional.empty()` if identifier is null/blank, not found, or an external lookup fails |

#### Registered Handler Implementations

| Order | Class | Scope Support | Repository / Helper | Input Field |
|---|---|---|---|---|
| `10` | `BiologicalObjectByLocalUniprotId` | `ALL`, `LOCAL_ONLY` | `BiologicalObjectRepository#findByUniprotId` | `config.getUniprotId()` |
| `20` | `BiologicalObjectByLocalHgncId` | `ALL`, `LOCAL_ONLY` | `BiologicalObjectRepository#findByHgncId` | `config.getHgncId()` |
| `30` | `BiologicalObjectByLocalSymbol` | `ALL`, `LOCAL_ONLY` | `BiologicalObjectRepository#findBySymbol` | `config.getSymbol()` |
| `40` | `BiologicalObjectByUniprotId` | `ALL` only | `UniprotRepository` + `ExternalBiologicalObjectEnricher` | `config.getUniprotId()` |
| `50` | `BiologicalObjectByHgncId` | `ALL` only | `HGNCRepository` + `ExternalBiologicalObjectEnricher` | `config.getHgncId()` |
| `60` | `BiologicalObjectBySymbol` | `ALL` only | `HGNCRepository` + `ExternalBiologicalObjectEnricher` | `config.getSymbol()` |

### 4. `ExternalBiologicalObjectEnricher` (New — package-private `@ApplicationScoped` helper)

Encapsulates shared external mapping and cross-enrichment between HGNC and UniProt responses:
- `BiologicalObject buildFromHgnc(HGNCResponse hgncResponse)`: Builds `BiologicalObject` from HGNC fields (`hgncId`, `symbol`, `name`, `locusType`, `ensemblGeneId`, `synonyms`, `uniprotId`, `geneFamilies`, `prevSymbol`) and enriches with UniProt (`synonyms` + `geneOntology`) if `uniprotId` is non-blank and `UniprotRepository#findInfo` returns non-null.
- `BiologicalObject buildFromUniprot(UniprotResponse uniprotResponse, String uniprotId)`: Builds `BiologicalObject` from UniProt fields (`symbol`, `name`, `uniprotId`, `synonyms`, `geneOntology`) and enriches with HGNC (`hgncId`, `locusType`, `ensemblGeneId`, `prevSymbol`, `geneFamilies`, `synonyms`) if `HGNCRepository#findUniprotIdInformation` returns non-null.
- Private helper `buildGeneOntology(UniprotResponse uniprotResponse)`: Single source of truth for constructing `GeneOntology` (`biologicalProcess`, `molecularFunction`, `cellularComponent`).

### 5. Existing Domain Models (Unchanged)

- **`BiologicalObjectConfig`** (`domain.models.pipeline_config`): `uniprotId`, `hgncId`, `symbol` (all optional `String`).
- **`BiologicalObject`** (`domain.models`): `id`, `symbol`, `name`, `locusType`, `ensemblGeneId`, `hgncId`, `uniprotId`, `meshId`, `synonyms`, `geneOntology`, `geneFamilies`, `tissues`, `prevSymbol`, `transcriptionFactor`.

## Validation Rules

1. `BiologicalObjectSearch#request(config)`:
   - `config == null` → throws `ApiException(GeneralError.BAD_REQUEST, 400, "Biological object config must not be null")`.
2. `BiologicalObjectSearch#findByTypeAndValue(type, value)`:
   - `type == null` or not in `BiologicalObjectEnum` → throws `ApiException(GeneralError.BAD_REQUEST, 400, ...)`.
3. Every `BiologicalObjectChainHandler#handle(config)`:
   - Corresponding identifier (`uniprotId`, `hgncId`, or `symbol`) is `null` or `isBlank()` → returns `Optional.empty()` without calling repositories.
4. External handlers (`BiologicalObjectByUniprotId`, `BiologicalObjectByHgncId`, `BiologicalObjectBySymbol`):
   - Primary repository returns `null` → returns `Optional.empty()` (no `NullPointerException`).
   - Repository throws `Exception` → logs error via `@Slf4j` and returns `Optional.empty()`.

## State & Flow Diagram

```text
request(config)
  └─[config == null]──> throw ApiException(400)
  └─[scope = ALL]──> LocalUniprot(10) ─> LocalHgnc(20) ─> LocalSymbol(30)
                        ─> ExternalUniprot(40) ─> ExternalHgnc(50) ─> ExternalSymbol(60)
                        ─> miss: BiologicalObject.builder().symbol(config.getSymbol()).build()

findByTypeAndValue(type, value)
  └─[type null/unknown]──> throw ApiException(400)
  └─[map type -> BiologicalObjectConfig, scope = LOCAL_ONLY]
        ──> LocalUniprot(10) ─> LocalHgnc(20) ─> LocalSymbol(30)
        ──> miss: null (no external calls, no fallback)
```
