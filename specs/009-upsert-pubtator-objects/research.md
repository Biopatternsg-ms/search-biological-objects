# Research & Technical Decisions: Upsert Biological Objects from PubTator

**Feature**: `009-upsert-pubtator-objects`  
**Date**: 2026-12-23  
**Spec**: [spec.md](spec.md)

## 1. Asynchronous Dispatch & Request/Session Context Propagation

- **Decision**: Create `AsyncPubtatorObjectsDispatcher` in `com.biopatternsg.infrastructure.adapters.in` following the exact context-propagation pattern of `AsyncPipelineDispatcher` (`CompletableFuture.runAsync`, ArC `ManagedContext` activation/termination, and `SessionUtil` `MultivaluedHashMap` copy/restore). Return early without spawning a background task when the mapped list is `null` or empty.
- **Rationale**:
  - `BiologicalObjectController` stays completely free of `Arc.container()`, `CompletableFuture`, `SessionUtil`, and `if/else` branching (Constitution Principle III).
  - Downstream `OntologiesService` calls require the caller's `SessionUtil` headers inside an active CDI request context after the `202 Accepted` HTTP response is returned.
  - Leaving `AsyncPipelineDispatcher` untouched eliminates regression risk on the existing pipeline launch flow.
  - Returning early in `AsyncPubtatorObjectsDispatcher.dispatch(...)` for empty/null lists satisfies Q3 (`FR-009`: immediate `202 Accepted` with `totalObjects: 0` and no background thread spawned) while keeping the controller branch-free.
- **Alternatives Considered**:
  - *Mutating `AsyncPipelineDispatcher` into a generic runner*: Rejected to avoid unnecessary churn on existing pipeline code and tests; the context-propagation code is ~30 lines and self-contained.
  - *Quarkus SmallRye Reactive Messaging / Vert.x EventBus*: Rejected as over-engineered; the project already standardizes on `CompletableFuture.runAsync` + `Arc.container().requestContext()` in `AsyncPipelineDispatcher`.

## 2. Case-Insensitive Exact Synonym Lookup in MongoDB

- **Decision**: Add `List<BiologicalObject> findBySynonymIgnoreCase(String synonym)` to `BiologicalObjectRepository` (outbound port) and implement it in `BiologicalObjectRepositoryAdapter` by delegating to a new method `findBySynonymIgnoreCase(String synonym)` on `BiologicalObjectRepositoryDB` using an anchored, regex-escaped MongoDB query: `find("{'synonyms': {$regex: ?1, $options: 'i'}}", "^" + Pattern.quote(synonym.trim()) + "$").list()`. Return `List.of()` immediately when `synonym` is `null` or blank.
- **Rationale**:
  - `Pattern.quote(...)` escapes regex metacharacters (`(`, `)`, `[`, `]`, `+`, `.`, `*`, `?`, etc.) common in biochemical names (e.g., `"IL-1(BETA)"`, `"Cholest-5-en-3-ol"`), preventing partial matches or regex syntax errors.
  - Anchoring with `^...$` guarantees exact full-synonym matching while `$options: 'i'` matches uppercase PubTator names against mixed/lowercase HGNC/UniProt synonyms.
  - Delegating through `BiologicalObjectRepositoryDB` (injected Panache repository) instead of static `BiologicalObjectCollection.find(...)` makes `BiologicalObjectRepositoryAdapter` cleanly unit-testable with Mockito.
- **Alternatives Considered**:
  - *Exact case-sensitive `findBySynonym`*: Rejected because PubTator submits uppercase names (`"CHOLESTEROL"`) that fail to match `"cholesterol"` or `"Cholesterol"`, causing duplicate MongoDB documents.
  - *MongoDB collation index (`strength: 2`)*: Deferred/rejected as a primary dependency because it requires database-level index migration across environments, whereas anchored `$regex` with `$options: 'i'` works immediately on existing collections without schema migration.

## 3. Biotypes Normalization & Deduplication in `BiologicalObject`

- **Decision**: Add `private List<String> biotypes;` to `BiologicalObject` and a null-safe helper `addBiotypes(Collection<String> newBiotypes)` that ignores `null`/blank entries, trims leading/trailing whitespace, normalizes to UPPERCASE (`Locale.ROOT`), and deduplicates case-insensitively against any existing values in `this.biotypes`.
- **Rationale**:
  - Directly implements Clarifications Session 2026-12-23 Q2 (`FR-001`): uniform uppercase biotype values (e.g., `"PROTEIN"`, `"LIGAND"`) regardless of source casing.
  - Mirrors the defensive initialization pattern of `addIdentifiers(...)` and `addSynonyms(...)` in `BiologicalObject.java` (handles `null` or immutable lists by copying into a mutable `ArrayList`).
- **Alternatives Considered**:
  - *Preserving first-seen casing*: Rejected per Q2 clarification.
  - *Using `Set<String>` instead of `List<String>`*: Rejected because `requirements.md` and `BiologicalObjectDetailDTO` specify `List<String> biotypes` (consistent with `identifiers`, `geneFamilies`, `tissues`, `prevSymbol`).

## 4. Partial-Batch Resilience vs. Request-Level Bean Validation

- **Decision**: Define `PubtatorBiologicalObjectRequest(String name, List<String> biotypes, List<String> synonyms)` as a Java `record` in `com.biopatternsg.infrastructure.adapters.dtos`, and do **not** annotate the controller's list parameter with `@Valid` (or `@NotBlank` that would trigger synchronous `400 Bad Request` on a single malformed item). Instead, accept the batch immediately with `202 Accepted` and validate each item inside `PubtatorBiologicalObjectServiceImpl`, skipping items with `null` or blank `name` with `log.warn(...)` and incrementing the `skipped` counter.
- **Rationale**:
  - Directly implements Clarifications Session 2026-12-23 Q1 (`FR-003`, `FR-009`): a single malformed PubTator item must not reject the entire batch and block valid entities.
  - Keeps `BiologicalObjectController` free of validation branching logic.
- **Alternatives Considered**:
  - *`@Valid` with `@NotBlank` on `PubtatorBiologicalObjectRequest.name`*: Rejected per Q1 clarification because JAX-RS Bean Validation would reject the entire batch synchronously with HTTP `400` if any single item had a blank `name`.

## 5. Duplicate-Prevention Guard & Ontology Fault Isolation

- **Decision**: Inside `PubtatorBiologicalObjectServiceImpl.upsertAll(List<PubtatorBiologicalObject> pubtatorObjects)`:
  1. Process items **sequentially** so duplicate names within the same batch match records persisted by earlier items.
  2. Track metrics (`received`, `created`, `updated`, `skipped`, `failed`) in a private `BatchMetrics` holder and emit structured `@Slf4j` start and completion logs.
  3. On local synonym hit (`!matches.isEmpty()`): merge `item.name()`, `item.synonyms()`, and `item.biotypes()` into each matched `BiologicalObject` and call `biologicalObjectRepository.update(matched)` (no external search, no ontology calls).
  4. On local synonym miss: call `biologicalObjectSearchService.request(BiologicalObjectConfig.builder().symbol(item.name()).build())`, merge `item.name()`, `item.synonyms()`, and `item.biotypes()`, then check `resolved.getId()`:
     - If `resolved.getId() != null`: call `biologicalObjectRepository.update(resolved)` and increment `updated` (prevents duplicate documents when chain resolution matched locally via symbol/HGNC/UniProt).
     - If `resolved.getId() == null`: save via `biologicalObjectRepository.save(resolved)`, increment `created`, and invoke `buildGeneOntologyTree` and `buildMeshOntologyTree` inside separate `try/catch (Exception e)` blocks that log errors via `@Slf4j` without failing the persisted object or batch.
  5. Wrap each item's processing in `try/catch (Exception e)` to log the error, increment `failed`, and continue processing remaining items.
- **Rationale**:
  - Guarantees zero duplicate documents across all three paths (local synonym hit, intra-batch duplicate, and chain-resolved local symbol/HGNC/UniProt hit).
  - Isolates `ontologies` microservice outages independently for Gene Ontology and MeSH trees.
  - Keeps all methods under the 3-parameter maximum (Constitution Principle IV).
- **Alternatives Considered**:
  - *Parallel stream processing*: Rejected because concurrent processing of duplicate names within the same batch would create race conditions and duplicate MongoDB documents.
  - *Single `try/catch` around both ontology calls*: Rejected because a Gene Ontology failure would unnecessarily skip MeSH ontology tree construction.
