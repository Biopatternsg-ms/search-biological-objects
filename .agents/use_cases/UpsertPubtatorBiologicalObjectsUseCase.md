# UpsertPubtatorBiologicalObjectsUseCase

## 1. Business Problem and Purpose
Downstream literature-mining workflows (e.g., PubTator entity extraction) produce batches of biological entities containing a primary `name`, optional `biotypes` (such as `LIGAND` or `PROTEIN`), and optional `synonyms`. `search-biological-objects` must ingest these batches asynchronously (returning `202 Accepted` immediately), deduplicate against local biological objects via case-insensitive synonym matching, enrich unmatched entities through the existing biological object resolution chain, prevent duplicate documents when chain resolution discovers an already-persisted entity, persist `biotypes` (normalized to trimmed uppercase) and missing `synonyms`, and trigger Gene Ontology and MeSH ontology tree builds for newly created records.

## 2. Contracts
- **Inbound Port:** `com.biopatternsg.domain.port.in.UpsertPubtatorBiologicalObjects`
  - `void execute(List<PubtatorBiologicalObject> pubtatorObjects)`
- **Outbound Ports (delegated via Application Service):**
  - `BiologicalObjectRepository` (`findBySynonymIgnoreCase`, `save`, `update`)
- **Application Services:**
  - `PubtatorBiologicalObjectService` (`com.biopatternsg.application.services.PubtatorBiologicalObjectService`)
  - Internally coordinates `BiologicalObjectSearchService` and `OntologiesService`
- **Delivery Adapter:** `BiologicalObjectController` (`POST /biological-object/pubtator`) via `AsyncPubtatorObjectsDispatcher` (`infrastructure.adapters.in.AsyncPubtatorObjectsDispatcher`).

## 3. Execution Flow
1. `BiologicalObjectController` maps the incoming `List<PubtatorBiologicalObjectRequest>` via `BiologicalObjectDtoMapper.pubtatorRequestListToModels(...)`, dispatches to `AsyncPubtatorObjectsDispatcher.dispatch(...)`, and immediately returns `202 Accepted` with `PubtatorObjectsAcceptedResponse(message, totalObjects)`.
2. `AsyncPubtatorObjectsDispatcher` short-circuits without spawning background work if the list is `null` or empty; otherwise it copies `SessionUtil` headers into a `MultivaluedHashMap` and runs `CompletableFuture.runAsync(...)`, activating ArC's `ManagedContext`, restoring `SessionUtil`, and calling `UpsertPubtatorBiologicalObjects.execute(...)`.
3. `UpsertPubtatorBiologicalObjectsUseCase` returns early when the list is `null` or empty and otherwise delegates to `PubtatorBiologicalObjectService.upsertAll(...)`.
4. `PubtatorBiologicalObjectServiceImpl` logs batch start and iterates sequentially over each `PubtatorBiologicalObject`:
   - Skips items with `null` or blank `name` with a warning log (`skipped++`).
   - Queries `biologicalObjectRepository.findBySynonymIgnoreCase(item.name())`.
   - **If local matches exist:** merges `item.name()`, `item.synonyms()`, and `item.biotypes()` (trimmed uppercase deduplicated) into each matched `BiologicalObject`, calls `biologicalObjectRepository.update(matched)`, and increments `updated` without invoking external search or ontology builds.
   - **If no local synonym match exists:** calls `biologicalObjectSearchService.request(BiologicalObjectConfig.builder().symbol(item.name()).build())` and merges incoming `synonyms` and `biotypes`:
     - If `resolved.getId() != null` (existing local record discovered via symbol/HGNC/UniProt), calls `biologicalObjectRepository.update(resolved)` and increments `updated` without creating duplicates or rebuilding ontologies.
     - If `resolved.getId() == null` (new record), calls `biologicalObjectRepository.save(resolved)`, increments `created`, and triggers `ontologiesService.buildGeneOntologyTree(saved.getGeneOntology())` and `ontologiesService.buildMeshOntologyTree(saved)`.
5. Logs structured batch completion metrics (`received`, `created`, `updated`, `skipped`, `failed`).

## 4. Sequence Diagram
```mermaid
sequenceDiagram
    participant Client as Caller
    participant C as BiologicalObjectController
    participant D as AsyncPubtatorObjectsDispatcher
    participant UC as UpsertPubtatorBiologicalObjectsUseCase
    participant S as PubtatorBiologicalObjectService
    participant Repo as BiologicalObjectRepository
    participant Search as BiologicalObjectSearchService
    participant Ont as OntologiesService

    Client->>C: POST /biological-object/pubtator (List)
    C->>D: dispatch(pubtatorObjects)
    C-->>Client: 202 Accepted (PubtatorObjectsAcceptedResponse)
    D->>UC: [async + RequestContext] execute(pubtatorObjects)
    UC->>S: upsertAll(pubtatorObjects)
    loop For each PubtatorBiologicalObject
        S->>Repo: findBySynonymIgnoreCase(item.name)
        Repo-->>S: List<BiologicalObject>
        alt Local synonym match found
            S->>S: addSynonyms(item) & addBiotypes(item)
            S->>Repo: update(matchedObject)
        else No local synonym match
            S->>Search: request(BiologicalObjectConfig(symbol=item.name))
            Search-->>S: BiologicalObject
            S->>S: addSynonyms(item) & addBiotypes(item)
            alt biologicalObject.id != null (resolved existing local record)
                S->>Repo: update(biologicalObject)
            else biologicalObject.id == null (new record)
                S->>Repo: save(biologicalObject)
                Repo-->>S: savedBiologicalObject
                S->>Ont: buildGeneOntologyTree(saved.geneOntology)
                S->>Ont: buildMeshOntologyTree(saved)
            end
        end
    end
    S-->>UC: void (logs batch summary)
```

## 5. Exceptions and Failure Scenarios
- **Null or empty batch:** `AsyncPubtatorObjectsDispatcher` returns immediately without spawning a background task, and the REST endpoint responds with `202 Accepted` and `totalObjects: 0`.
- **Null or blank item `name`:** Logged as a warning, counted as `skipped`, and skipped without aborting remaining items.
- **Ontology service outage:** `buildGeneOntologyTree` and `buildMeshOntologyTree` are wrapped in independent `try/catch` blocks so failures are logged without rolling back the saved `BiologicalObject` or aborting remaining items.
- **Per-item processing error:** Caught and logged per item (`failed++`), allowing subsequent items in the batch to continue processing.
- **Uncaught background exception:** Caught and logged in `AsyncPubtatorObjectsDispatcher` while guaranteeing `ManagedContext.terminate()` in `finally`.
