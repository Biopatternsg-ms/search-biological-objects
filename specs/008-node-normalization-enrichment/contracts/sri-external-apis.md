# External & Domain Port Contracts: SRI Node Normalization & Name Resolution

**Feature**: `008-node-normalization-enrichment`  
**Date**: 2026-12-18

## 1. Domain Outbound Ports (`com.biopatternsg.domain.port.out.external_repositories`)

### `NodeNormalizationRepository`
```java
public interface NodeNormalizationRepository {
    Optional<NormalizedNodeResult> findNormalizedNode(String curie);
}
```
- **Contract**:
  - Returns `Optional.empty()` when `curie` is `null`/blank, when the SRI API returns `{"<curie>": null}` or no equivalent identifiers, or when a client/network error occurs.
  - Never throws unchecked HTTP/network exceptions to the application layer.

### `NameResolutionRepository`
```java
public interface NameResolutionRepository {
    Optional<NameResolutionResult> lookupBySymbol(String symbol);
}
```
- **Contract**:
  - Returns `Optional.empty()` when `symbol` is `null`/blank, when the SRI API returns `[]`, or when a client/network error occurs.
  - Never throws unchecked HTTP/network exceptions to the application layer.

## 2. MicroProfile REST Client Contracts (`com.biopatternsg.infrastructure.clients.external_clients`)

### `NodeNormalizationHttpClient`
- **Config Key**: `node-normalization-api`
- **Property**: `node-normalization-api/mp-rest/url=${NODE_NORMALIZATION_URL:https://nodenormalization-sri.renci.org}`
- **Endpoint**: `GET /get_normalized_nodes?curie={curie}` (`Produces: application/json`)
- **Return Type**: `Map<String, NormalizedNodeDTO>`

### `NameResolutionHttpClient`
- **Config Key**: `name-resolution-api`
- **Property**: `name-resolution-api/mp-rest/url=${NAME_RESOLUTION_URL:https://name-resolution-sri.renci.org}`
- **Endpoint**: `GET /lookup?string={value}&limit={limit}` (`Produces: application/json`, called with `limit = 1`)
- **Return Type**: `List<NameResolutionItemDTO>`

## 3. Delivery Response Impact

- `BiologicalObjectDetailDTO` includes `List<String> identifiers`.
- `BiologicalObjectDTO` (summary DTO) is unchanged.
- `GET /biological-object/search/{type}/{value}` remains strictly `LOCAL_ONLY` (zero external calls to Node Normalization or Name Resolution).
