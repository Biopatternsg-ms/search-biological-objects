# Data Model: Durable Queue-Based Processing for PubTator Biological Objects

**Feature**: `010-pubtator-rabbitmq-queue-processing`  
**Date**: 2026-12-24

## 1. Domain Models (Existing — Unchanged)

### `PubtatorBiologicalObject` (`com.biopatternsg.domain.models`)
Immutable Java `record` representing a single biological entity extracted from PubTator.

| Field | Type | Constraints / Validation |
|-------|------|--------------------------|
| `name` | `String` | Required for processing; items with `null` or blank `name` are skipped at enqueue time and guarded again at consume time. |
| `biotypes` | `List<String>` | Optional; null-safe normalization (trimmed, UPPERCASE, case-insensitive deduplicated) when merged into `BiologicalObject`. |
| `synonyms` | `List<String>` | Optional; null-safe deduplicated merge (along with `name`) into `BiologicalObject`. |

### `BiologicalObject` (`com.biopatternsg.domain.models`)
Core catalog entity persisted in MongoDB (`BiologicalObjectCollection`).

- **Identity**: `id` (`String`, MongoDB ObjectId string; `null` for newly resolved unsaved entities, non-null for existing catalog records).
- **Key Fields**: `name`, `symbol`, `synonyms`, `biotypes`, `geneOntology`, `mesh`, external identifiers (HGNC, UniProt, NCBI, etc.).
- **Mutation Helpers**: `addSynonyms(List<String>)`, `addBiotypes(List<String>)`.

## 2. Infrastructure Delivery & Messaging DTOs

### `PubtatorBiologicalObjectRequest` (`com.biopatternsg.infrastructure.adapters.dtos` — Existing)
HTTP request item DTO for `POST /biological-object/pubtator`.

| Field | Type | Description |
|-------|------|-------------|
| `name` | `String` | Primary PubTator entity name |
| `biotypes` | `List<String>` | Optional list of biological types |
| `synonyms` | `List<String>` | Optional list of synonyms |

### `PubtatorObjectsAcceptedResponse` (`com.biopatternsg.infrastructure.adapters.dtos` — Existing)
HTTP `202 Accepted` response DTO for `POST /biological-object/pubtator`.

| Field | Type | Description |
|-------|------|-------------|
| `message` | `String` | Confirmation message (e.g., `"PubTator biological objects queued for processing"`) |
| `totalObjects` | `int` | Exact count of valid objects successfully published to RabbitMQ |

### `PubtatorObjectMessage` (`com.biopatternsg.infrastructure.adapters.dtos` — New)
Immutable Java `record` representing a single JSON message published to and consumed from RabbitMQ (`pubtator-objects-queue`).

| Field | Type | JSON Property | Notes |
|-------|------|---------------|-------|
| `name` | `String` | `name` | Non-blank PubTator entity name |
| `biotypes` | `List<String>` | `biotypes` | Defensive empty list (`List.of()`) when null |
| `synonyms` | `List<String>` | `synonyms` | Defensive empty list (`List.of()`) when null |

- Implements explicit `toString()` automatically as a Java `record` (Constitution Principle IV).
- Converted to/from `PubtatorBiologicalObject` by `PubtatorMessageMapper` (`public final` stateless utility class).

## 3. Lifecycle & State Transitions

```mermaid
stateDiagram-v2
    [*] --> ReceivedInBatch: POST /biological-object/pubtator
    ReceivedInBatch --> SkippedAtEnqueue: null or blank name (warn log)
    ReceivedInBatch --> PublishFailed: RabbitMQ publish error (error log, excluded from totalObjects)
    ReceivedInBatch --> Queued: Published individually to pubtator-objects-queue (counted in totalObjects)

    Queued --> Dequeued: Single-concurrency consumer (max-inflight=1, @Blocking)
    Dequeued --> RejectedInvalid: Malformed payload or blank name (warn/error log, no requeue)
    Dequeued --> LocalMatchUpdated: Case-insensitive synonym match -> merge & update
    Dequeued --> ResolvedExistingUpdated: No synonym match -> external search returns id != null -> merge & update
    Dequeued --> ResolvedNewSaved: No synonym match -> external search returns id == null -> merge & save -> GO & MeSH builds (fault-tolerant)
    Dequeued --> ConsumerFailed: Unexpected error (error log, no infinite redelivery)

    LocalMatchUpdated --> [*]
    ResolvedExistingUpdated --> [*]
    ResolvedNewSaved --> [*]
    RejectedInvalid --> [*]
    ConsumerFailed --> [*]
```
