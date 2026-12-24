# Data Model: Consumer-Only PubTator Biological Object Queue Processing

**Feature**: `011-consume-only-pubtator-queue`  
**Date**: 2026-12-24

## 1. Preserved Entities

### `PubtatorObjectMessage` (`com.biopatternsg.infrastructure.adapters.dtos`)
Immutable Java `record` deserialized from RabbitMQ (`pubtator-objects-queue`) JSON messages published by `pubmed-integration`.

| Field | Type | Constraints / Validation |
|-------|------|--------------------------|
| `name` | `String` | Required; if `null` or blank, `PubtatorObjectQueueConsumer` logs a warning and skips without invoking the inbound port. |
| `biotypes` | `List<String>` | Optional; normalized to immutable non-null list (`List.of()` when null). |
| `synonyms` | `List<String>` | Optional; normalized to immutable non-null list (`List.of()` when null). |

### `PubtatorBiologicalObject` (`com.biopatternsg.domain.models`)
Immutable Java `record` passed into `ProcessPubtatorBiologicalObject.execute(...)` and `PubtatorBiologicalObjectService.upsert(...)`.

### `BiologicalObject` (`com.biopatternsg.domain.models`)
Core catalog entity persisted in MongoDB (`BiologicalObjectCollection`), updated or created with merged `synonyms`, normalized UPPERCASE `biotypes`, and Gene Ontology / MeSH associations.

## 2. Removed DTOs & Mapper Methods

- **Removed DTOs**:
  - `com.biopatternsg.infrastructure.adapters.dtos.PubtatorBiologicalObjectRequest`
  - `com.biopatternsg.infrastructure.adapters.dtos.PubtatorObjectsAcceptedResponse`
- **Removed Mapper Methods**:
  - `BiologicalObjectDtoMapper.pubtatorRequestToModel(...)`
  - `BiologicalObjectDtoMapper.pubtatorRequestListToModels(...)`
  - `PubtatorMessageMapper.toMessage(...)`

## 3. Consumer-Only Lifecycle & State Transitions

```mermaid
stateDiagram-v2
    [*] --> QueuedByUpstream: pubmed-integration publishes to exchange-pubtator-objects
    QueuedByUpstream --> Dequeued: Single-concurrency consumer (max-inflight=1, @Blocking)
    Dequeued --> SkippedInvalid: Null payload, malformed JSON, or null/blank name (warn/error log, no requeue)
    Dequeued --> LocalMatchUpdated: Case-insensitive synonym match -> merge & update
    Dequeued --> ResolvedExistingUpdated: No synonym match -> external search returns id != null -> merge & update
    Dequeued --> ResolvedNewSaved: No synonym match -> external search returns id == null -> merge & save -> GO & MeSH builds (fault-tolerant)
    Dequeued --> ConsumerFailed: Unexpected error (error log, no infinite redelivery)

    SkippedInvalid --> [*]
    LocalMatchUpdated --> [*]
    ResolvedExistingUpdated --> [*]
    ResolvedNewSaved --> [*]
    ConsumerFailed --> [*]
```
