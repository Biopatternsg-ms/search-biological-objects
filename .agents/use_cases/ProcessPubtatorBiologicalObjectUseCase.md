# ProcessPubtatorBiologicalObjectUseCase

## 1. Business Problem and Purpose
Once PubTator biological entities are placed individually on the durable RabbitMQ queue (`pubtator-objects-queue`), `search-biological-objects` must process them strictly one at a time sequentially (`max-inflight-messages=1`, `@Blocking`) to prevent MongoDB and external biological API overload while preserving all local deduplication, canonical duplicate prevention, `biotypes`/`synonyms` enrichment, and Gene Ontology / MeSH ontology tree-building rules.

## 2. Contracts
- **Inbound Port:** `com.biopatternsg.domain.port.in.ProcessPubtatorBiologicalObject`
  - `void execute(PubtatorBiologicalObject pubtatorObject)`
- **Application Service:** `com.biopatternsg.application.services.PubtatorBiologicalObjectService`
  - `void upsert(PubtatorBiologicalObject pubtatorObject)`
  - Internally coordinates `BiologicalObjectRepository`, `BiologicalObjectSearchService`, and `OntologiesService`.
- **Inbound Messaging Adapter:** `PubtatorObjectQueueConsumer` (`infrastructure.adapters.in.messaging.PubtatorObjectQueueConsumer`), listening on `@Incoming("pubtator-objects-in")` with `@Blocking` and `@ActivateRequestContext`.

## 3. Execution Flow
1. `PubtatorObjectQueueConsumer` receives a single JSON message (`JsonObject`) from `pubtator-objects-in` (`max-inflight-messages=1`, `@Blocking`, `@ActivateRequestContext`).
2. `PubtatorObjectQueueConsumer` maps the payload to `PubtatorObjectMessage` and converts it to `PubtatorBiologicalObject` via `PubtatorMessageMapper.toDomain(...)`, then invokes `ProcessPubtatorBiologicalObject.execute(domainObject)`.
3. `ProcessPubtatorBiologicalObjectUseCase` validates that `pubtatorObject` is non-null and has a non-blank `name` (logging a warning and returning early if invalid), then delegates to `PubtatorBiologicalObjectService.upsert(pubtatorObject)`.
4. `PubtatorBiologicalObjectServiceImpl.upsert(...)` executes single-object resolution:
   - Queries `biologicalObjectRepository.findBySynonymIgnoreCase(item.name())`.
   - **If local synonym match(es) exist:** merges `item.name()`, `item.synonyms()`, and `item.biotypes()` (trimmed uppercase deduplicated) into each matched `BiologicalObject` and calls `biologicalObjectRepository.update(matched)` without invoking external search or ontology builds.
   - **If no local synonym match exists:** invokes `biologicalObjectSearchService.request(BiologicalObjectConfig.builder().symbol(item.name()).build())` and merges incoming `synonyms` and `biotypes`:
     - If `resolved == null`, logs a warning and returns.
     - If `resolved.getId() != null`, calls `biologicalObjectRepository.update(resolved)` to avoid duplicates without rebuilding ontologies.
     - If `resolved.getId() == null`, calls `biologicalObjectRepository.save(resolved)` and triggers `ontologiesService.buildGeneOntologyTree(saved.getGeneOntology())` and `ontologiesService.buildMeshOntologyTree(saved)`.

## 4. Sequence Diagram
```mermaid
sequenceDiagram
    participant MQ as RabbitMQ (pubtator-objects-queue)
    participant Cons as PubtatorObjectQueueConsumer
    participant UC as ProcessPubtatorBiologicalObjectUseCase
    participant S as PubtatorBiologicalObjectService
    participant Repo as BiologicalObjectRepository
    participant Search as BiologicalObjectSearchService
    participant Ont as OntologiesService

    Note over MQ,Cons: Strictly sequential consumption (max-inflight-messages=1, @Blocking)
    MQ->>Cons: deliver 1 JSON message
    Cons->>UC: execute(pubtatorObject)
    UC->>S: upsert(pubtatorObject)
    S->>Repo: findBySynonymIgnoreCase(item.name)
    Repo-->>S: List<BiologicalObject>
    alt Local synonym match found
        S->>S: addSynonyms & addBiotypes
        S->>Repo: update(matchedObject)
    else No local synonym match
        S->>Search: request(BiologicalObjectConfig(symbol=item.name))
        Search-->>S: BiologicalObject
        S->>S: addSynonyms & addBiotypes
        alt resolved.id != null
            S->>Repo: update(resolved)
        else resolved.id == null
            S->>Repo: save(resolved)
            Repo-->>S: saved
            S->>Ont: buildGeneOntologyTree(saved.geneOntology)
            S->>Ont: buildMeshOntologyTree(saved)
        end
    end
    Cons-->>MQ: ACK
```

## 5. Exceptions and Failure Scenarios
- **Null or malformed JSON payload:** Caught and logged in `PubtatorObjectQueueConsumer` (paired with connector `failure-strategy=reject`) so the consumer never enters an infinite redelivery loop.
- **Null or blank `name`:** Logged as a warning and skipped in `ProcessPubtatorBiologicalObjectUseCase` (and guarded defensively in `PubtatorBiologicalObjectServiceImpl`).
- **Ontology service outage:** `buildGeneOntologyTree` and `buildMeshOntologyTree` are wrapped in independent `try/catch` blocks so failures are logged without rolling back the persisted `BiologicalObject` or stalling the queue.
- **Unexpected processing/repository exception:** Caught and logged in `PubtatorObjectQueueConsumer` so subsequent messages in `pubtator-objects-queue` continue processing uninterrupted.
