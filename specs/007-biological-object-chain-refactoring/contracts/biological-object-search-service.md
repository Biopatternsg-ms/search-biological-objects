# Service & Endpoint Contract: Biological Object Search

**Feature**: `007-biological-object-chain-refactoring`  
**Date**: 2026-12-18

## 1. Application Service Contract (`BiologicalObjectSearchService`)

Interface: `com.biopatternsg.application.services.BiologicalObjectSearchService` (unchanged signature).

### `BiologicalObject request(BiologicalObjectConfig biologicalObjectConfig)`

- **Purpose**: Resolve a `BiologicalObject` using the full ordered Chain of Responsibility (`ALL` scope: local MongoDB handlers first, then external UniProt/HGNC handlers).
- **Preconditions**: `biologicalObjectConfig` MUST be non-null; otherwise throws `ApiException(GeneralError.BAD_REQUEST, 400, ...)`.
- **Resolution Order**:
  1. `BiologicalObjectByLocalUniprotId` (order `10`)
  2. `BiologicalObjectByLocalHgncId` (order `20`)
  3. `BiologicalObjectByLocalSymbol` (order `30`)
  4. `BiologicalObjectByUniprotId` (order `40`)
  5. `BiologicalObjectByHgncId` (order `50`)
  6. `BiologicalObjectBySymbol` (order `60`)
- **Return Value**: First resolved `BiologicalObject`, or `BiologicalObject.builder().symbol(config.getSymbol()).build()` if no handler resolves a match.

### `BiologicalObject findByTypeAndValue(String type, String value)`

- **Purpose**: Resolve a stored `BiologicalObject` by type and value strictly in `LOCAL_ONLY` scope.
- **Preconditions**: `type` MUST match one of `BiologicalObjectEnum`:
  - `"local_uniprot"` or `"uniprot"` → searches local store by `uniprotId`
  - `"local_hgnc"` or `"hgnc"` → searches local store by `hgncId`
  - `"local_symbol"` or `"symbol"` → searches local store by `symbol`
- **Error Behavior**: If `type` is `null`, blank, or unrecognized (including removed `"user_uniprot"`, `"user_hgnc"`, `"user_symbol"`), throws `ApiException(GeneralError.BAD_REQUEST, 400, ...)`.
- **Return Value**: Matching `BiologicalObject` from local persistence, or `null` if not found (zero external API calls, no fallback object).

## 2. REST Endpoint Behavior (`GET /biological-object/search/{type}/{value}`)

- **Inbound Port**: `com.biopatternsg.domain.port.in.FindBiologicalObject#execute(String type, String value)`
- **Controller**: `BiologicalObjectController#find` (unchanged)
- **Path Parameters**:
  - `type`: One of `local_uniprot`, `local_hgnc`, `local_symbol`, `uniprot`, `hgnc`, `symbol`.
  - `value`: Identifier value to search in the local biological objects store.
- **Responses**:
  - `200 OK`: Mapped `BiologicalObjectResponse` when found (or empty/null payload if absent, matching existing controller behavior).
  - `400 Bad Request`: Mapped centrally by `ApiExceptionMapper` when `type` is invalid or unsupported.
