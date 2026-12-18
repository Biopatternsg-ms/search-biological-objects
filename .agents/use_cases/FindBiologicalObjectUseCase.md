# FindBiologicalObjectUseCase

## 1. Business Problem and Purpose
Clients and internal services need to look up a stored `BiologicalObject` by an identifier type (UniProt ID, HGNC ID, or gene symbol) and its corresponding value. Because biological objects in MongoDB are shared globally, this use case delegates to the unified stateless Chain of Responsibility via `BiologicalObjectSearchService#findByTypeAndValue` strictly in `LOCAL_ONLY` scope—querying only local persistence without calling external APIs or synthesizing fallback objects.

## 2. Contracts
- **Inbound Port:** `com.biopatternsg.domain.port.in.FindBiologicalObject`
  - `BiologicalObject execute(String type, String value)`
- **Outbound Ports:** Delegated internally via local chain handlers (`BiologicalObjectRepository`).
- **Application Services:** `BiologicalObjectSearchService` (`com.biopatternsg.application.services.BiologicalObjectSearchService`), implemented by `BiologicalObjectSearch` (`com.biopatternsg.application.services.impl.biological_object_strategy.BiologicalObjectSearch`).
- **Supported Types (`BiologicalObjectEnum`):** `local_uniprot`, `local_hgnc`, `local_symbol`, `uniprot`, `hgnc`, `symbol` (all execute strictly in `LOCAL_ONLY` scope).
- **Delivery Adapter:** `BiologicalObjectController#find` (`GET /biological-object/search/{type}/{value}`).

## 3. Execution Flow
1. Receive `type` and `value` via `FindBiologicalObject.execute(type, value)`.
2. Delegate to `biologicalObjectSearchService.findByTypeAndValue(type, value)`.
3. Validate `type` against `BiologicalObjectEnum` (throwing `ApiException` 400 if `null` or unsupported).
4. Map `(type, value)` to a `BiologicalObjectConfig` and execute the ordered stateless `BiologicalObjectChainHandler` chain with scope `LOCAL_ONLY` (`BiologicalObjectByLocalUniprotId` → `BiologicalObjectByLocalHgncId` → `BiologicalObjectByLocalSymbol`).
5. Return the matching `BiologicalObject`, or `null` if not found locally.

## 4. Sequence Diagram
```mermaid
sequenceDiagram
    participant C as BiologicalObjectController
    participant UC as FindBiologicalObjectUseCase
    participant SVC as BiologicalObjectSearchService
    participant H as Local Chain Handlers
    participant DB as BiologicalObjectRepository

    C->>UC: execute(type, value)
    UC->>SVC: findByTypeAndValue(type, value)
    SVC->>H: handle(config) [LOCAL_ONLY]
    H->>DB: findByUniprotId / findByHgncId / findBySymbol
    DB-->>H: BiologicalObject or null
    H-->>SVC: Optional<BiologicalObject>
    SVC-->>UC: BiologicalObject or null
    UC-->>C: BiologicalObject or null
```

## 5. Exceptions and Failure Scenarios
- If `type` is `null` or does not match a supported `BiologicalObjectEnum` value (`local_uniprot`, `local_hgnc`, `local_symbol`, `uniprot`, `hgnc`, `symbol`), `BiologicalObjectSearch` throws `ApiException(GeneralError.BAD_REQUEST, 400, ...)`, which is mapped to an HTTP `400 Bad Request` response by `ApiExceptionMapper`.
- If no matching record exists in MongoDB, `findByTypeAndValue` returns `null` without invoking external repositories or generating a fallback object.
