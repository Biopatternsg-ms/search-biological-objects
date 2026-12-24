# Feature Specification: Durable Queue-Based Processing for PubTator Biological Objects

**Feature Branch**: `010-pubtator-rabbitmq-queue-processing`

**Created**: 2026-12-24

**Status**: Draft

**Input**: User description: "/speckit-specify basado en /home/yacson/Proyectos/biopatternsg-ms/SDD/biological-objects/10-pubtator-rabbitmq-queue-processing"

## Clarifications

### Session 2026-12-24

- Q: What should happen when publishing a biological object to the durable queue fails during a batch submission? → A: Log the publishing failure, continue attempting the remaining valid items in the batch, and return acceptance with `totalObjects` equal to only the count of successfully enqueued items.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Durable Queue-Based Ingestion of PubTator Batches (Priority: P1) 🎯 MVP

As a literature-mining pipeline submitting batches of biological entities extracted from PubTator,
I want each valid entity in my submitted batch to be placed individually onto a durable processing queue and receive an immediate acceptance confirmation reporting the count of enqueued entities,
So that pipeline runs are never blocked by enrichment latency and submitted entities are preserved even if the service restarts.

**Why this priority**: Replacing volatile in-memory background dispatch with durable, per-entity queueing is the foundational change that eliminates data loss on restarts and decouples submission from catalog and external lookup load.

**Independent Test**: Can be fully tested by submitting batches of PubTator entities (valid batches, batches with invalid blank-name entries, and empty batches), verifying an immediate acceptance confirmation with `totalObjects` equal to the count of valid enqueued entities, confirming zero catalog or external resolution calls occur during submission, and verifying one durable queue message is published per valid entity.

**Acceptance Scenarios**:

1. **Given** a valid batch of PubTator biological objects (e.g., `"CHOLESTEROL"` with biotype `"LIGAND"` and `"CYP11A1"` with biotype `"PROTEIN"`), **When** the caller submits the batch, **Then** the system enqueues each valid entity as an individual durable queue message without performing any catalog queries or external lookups during the request, and immediately returns an acceptance confirmation with a status message and `totalObjects: 2`.
2. **Given** a batch containing two valid entities and one entity with a missing or blank `name`, **When** the caller submits the batch, **Then** the system skips the invalid item with a warning log, enqueues only the two valid entities individually, emits a structured summary log of enqueued versus skipped counts, and immediately returns an acceptance confirmation with `totalObjects: 2`.
3. **Given** an empty (`[]`) or null batch submission, **When** the caller submits the batch, **Then** the system immediately returns an acceptance confirmation with `totalObjects: 0` without enqueueing any messages.
4. **Given** valid PubTator entities have been enqueued and are waiting to be processed, **When** the service restarts before processing completes, **Then** all pending queued entities remain preserved on the durable queue and are processed once the service resumes.

---

### User Story 2 - Strictly Sequential Single-Object Resolution & Enrichment (Priority: P1)

As a service operator managing concurrent literature-mining workloads,
I want queued PubTator biological entities to be dequeued and resolved strictly one at a time in sequence while preserving all existing catalog deduplication and ontology enrichment rules,
So that multiple simultaneous pipelines never overload catalog storage or external biological data providers and no duplicate catalog records are created.

**Why this priority**: Enforcing single-item sequential consumption provides the backpressure required to protect catalog storage and external biological providers while delivering the full biological object resolution and ontology enrichment value.

**Independent Test**: Can be fully tested by placing multiple PubTator entities onto the queue (including entities matching local synonyms, entities matching existing catalog records via external resolution, genuinely new entities, and duplicate names), verifying that only one entity is processed at a time and that every catalog update, new-entity creation, and ontology trigger matches existing business rules with zero duplicates.

**Acceptance Scenarios**:

1. **Given** multiple literature-mining pipelines submit PubTator batches concurrently, **When** the consumer processes the queue, **Then** queued entities are dequeued and processed strictly one at a time (at most one entity in flight per service instance), preventing concurrent catalog and external provider overload.
2. **Given** a dequeued entity whose `name` matches one or more existing local biological objects via exact case-insensitive synonym lookup, **When** the consumer processes the entity, **Then** missing incoming synonyms (including `name`) and biotypes are merged into each matched object and persisted without invoking external resolution or ontology tree builds.
3. **Given** a dequeued entity with no local synonym match whose external resolution returns an already-persisted biological object, **When** the consumer processes the entity, **Then** incoming synonyms and biotypes are merged into that existing record and updated in place without creating a duplicate or triggering ontology tree builds.
4. **Given** a dequeued entity with no local synonym match whose external resolution produces a brand-new biological object, **When** the consumer processes the entity, **Then** incoming synonyms and biotypes are merged, the entity is saved as a new catalog record, and both Gene Ontology and MeSH ontology tree builds are triggered.
5. **Given** the same entity name appears multiple times within a batch or across overlapping batches, **When** the queue processes each message sequentially, **Then** the first message persists the biological object and subsequent messages match it locally and merge any remaining synonyms and biotypes without creating duplicate records.

---

### User Story 3 - Queue Fault Isolation & Non-Blocking Error Handling (Priority: P2)

As a service operator monitoring background biological object ingestion,
I want malformed messages, single-entity processing errors, and ontology service outages to be isolated, logged, and prevented from entering infinite retry loops,
So that one problematic entity never stalls or blocks subsequent valid entities waiting in the queue.

**Why this priority**: In a strictly sequential queue, a single poison message or unhandled exception would halt all downstream ingestion unless errors are caught, logged, and rejected cleanly.

**Independent Test**: Can be fully tested by feeding (a) a malformed message or blank-name entity, (b) an entity that triggers an unexpected resolution or persistence failure, and (c) a newly created entity whose ontology build fails, followed by a valid entity—verifying that every failure is logged, no infinite redelivery loop occurs, newly persisted objects remain saved despite ontology failures, and the subsequent valid entity completes normally.

**Acceptance Scenarios**:

1. **Given** a queued message with a missing/blank `name` or malformed payload, **When** the consumer receives the message, **Then** the issue is logged, the message is rejected without re-queuing infinitely, and the consumer proceeds immediately to the next queued entity.
2. **Given** an unexpected error occurs while resolving or persisting a single queued entity, **When** the consumer handles the failure, **Then** the error is logged with diagnostic details, the message does not stall the queue in an infinite redelivery loop, and subsequent queued entities continue processing normally.
3. **Given** a newly created biological object for which Gene Ontology or MeSH tree construction fails due to an ontology service outage, **When** processing runs, **Then** the ontology error is logged independently, the newly persisted biological object remains saved in the catalog, and the consumer advances to the next queued entity.
4. **Given** a publishing error occurs while attempting to enqueue one valid entity in a multi-item batch, **When** the failure happens, **Then** the publishing failure is logged clearly, the system continues attempting to enqueue the remaining valid entities in the batch, and the acceptance confirmation reports `totalObjects` equal to only the count of successfully enqueued entities.

---

### User Story 4 - Removal of Legacy In-Memory Dispatch & Governance Synchronization (Priority: P3)

As a platform maintainer,
I want the superseded in-memory asynchronous batch processing workflow to be removed and all service architecture, use-case, and configuration documentation to reflect the durable queue-based workflow,
So that no dead code remains and operators have accurate setup and operational documentation.

**Why this priority**: Cleaning up obsolete artifacts and synchronizing documentation ensures long-term maintainability and compliance with project governance standards.

**Independent Test**: Can be fully tested by verifying that no legacy in-memory PubTator batch dispatcher artifacts or references remain, that automated unit and governance checks pass without requiring a live message broker, and that architecture, use-case, and operator configuration docs accurately describe both enqueuing and sequential consumption flows.

**Acceptance Scenarios**:

1. **Given** the durable queue-based workflow is active, **When** inspecting the service and submitting PubTator batches, **Then** all ingestion flows exclusively through the durable queue with zero dead code or obsolete references to the previous in-memory batch dispatcher.
2. **Given** an operator or maintainer reviews the service documentation, **When** consulting architecture, use-case, and environment setup guides, **Then** both the enqueuing and single-object consumption workflows and the required queue connection settings are accurately documented.

---

### Edge Cases

- **Empty or null batch submission**: Submitting `[]` or a null payload MUST immediately return an acceptance confirmation with `totalObjects: 0` without publishing any queue messages.
- **Mixed valid and invalid items in one batch**: Items with null or blank `name` MUST be skipped with a warning log during submission, while all valid items in the same batch are enqueued individually and counted in `totalObjects`.
- **Duplicate entity names within a batch or across concurrent batches**: Because queued items are processed strictly one at a time, an entity saved by an earlier message MUST be visible to subsequent messages so zero duplicate catalog records are created.
- **Service restart with pending queue backlog**: Durable queue persistence MUST retain unprocessed messages across service restarts so no accepted PubTator entities are lost.
- **Malformed or poison queue messages**: Corrupted payloads or invalid entities arriving on the queue MUST be logged and rejected without infinite redelivery loops so the sequential consumer never deadlocks.
- **Single-entity resolution or persistence failure**: An unexpected error on one queued entity MUST be caught and logged without halting consumption of subsequent messages.
- **Ontology service unavailability**: Failures during Gene Ontology or MeSH tree construction MUST be caught and logged independently so the persisted biological object is preserved and queue consumption continues.
- **Special characters and mixed casing in entity names**: Exact case-insensitive local synonym lookup MUST treat punctuation and special characters literally (e.g., `"TNF-ALPHA"`, `"IL-1(BETA)"`) so casing differences never cause missed matches or duplicates.
- **Queue publishing failure mid-batch**: If publishing a valid entity fails during batch submission, the error MUST be logged, the remaining valid entities in the batch MUST still be attempted, and `totalObjects` MUST reflect only the count of entities successfully published to the queue.
- **Isolated automated testing**: Automated unit and governance verification MUST execute cleanly without requiring a running external message broker.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: System MUST preserve the existing external submission contract for PubTator biological object batches, accepting a list of entity records (each with a primary `name`, optional `biotypes`, and optional `synonyms`) and immediately returning an acceptance confirmation containing a status message and `totalObjects` equal to the count of valid entities successfully enqueued.
- **FR-002**: System MUST handle null or empty batch submissions by immediately returning an acceptance confirmation with `totalObjects: 0` without enqueueing any messages.
- **FR-003**: System MUST iterate over each submitted batch during ingestion, skip any item with a null or blank `name` (logging a warning per skipped item), enqueue each valid entity as an individual message onto a durable processing queue, and emit a structured summary log reporting the enqueued, skipped, and failed-to-publish counts.
- **FR-004**: System MUST NOT perform catalog queries, external biological resolution, or ontology tree builds synchronously during the batch submission request.
- **FR-005**: System MUST persist queued entity messages durably so accepted biological objects survive service restarts and are processed once the service is available.
- **FR-006**: System MUST consume and process queued PubTator biological entities strictly sequentially—at most one entity in flight and under processing at a time per service instance—to protect catalog storage and external biological providers from concurrent overload.
- **FR-007**: System MUST validate each dequeued entity for a non-null record and non-blank `name` before executing resolution, logging and discarding invalid entries safely.
- **FR-008**: System MUST preserve the complete single-entity biological resolution and upsert behavior for each valid dequeued entity:
  - Perform exact, case-insensitive local synonym lookup (safely handling special characters); if one or more local records match, merge any missing incoming `synonyms` (including `name`) and `biotypes` into each matched record and persist updates without invoking external resolution or ontology tree builds.
  - If no local synonym match exists, invoke the existing biological object resolution workflow using `name`, merge incoming `synonyms` (including `name`) and `biotypes` into the resolved entity, and either update the existing record in place (when resolution discovers an already-persisted entity, without triggering ontology builds) or save it as a new catalog record and trigger both Gene Ontology and MeSH ontology tree builds.
- **FR-009**: System MUST isolate errors during message consumption, entity resolution, persistence, and ontology tree construction:
  - Gene Ontology and MeSH tree build failures MUST be logged independently without rolling back the newly persisted biological object or halting queue consumption.
  - Unexpected per-message deserialization, resolution, or persistence failures MUST be logged and rejected without triggering infinite redelivery loops so subsequent queued messages continue processing uninterrupted.
- **FR-010**: System MUST isolate and log any failure encountered when publishing a biological object message to the durable queue, continue attempting to publish the remaining valid items in the batch, and exclude failed publications from the `totalObjects` count returned in the acceptance confirmation.
- **FR-011**: System MUST remove the superseded in-memory asynchronous batch processing workflow and its obsolete artifacts so all PubTator ingestion operates exclusively through the durable queue.
- **FR-012**: System MUST support automated verification of both enqueuing and sequential consumption flows without requiring a live external message broker, and MUST synchronize the service's architecture, use-case, and operator configuration documentation with the new queue-based workflows and required queue connection parameters.

### Key Entities *(include if feature involves data)*

- **PubTator Biological Object Input**: Incoming biological entity submitted in a literature-mining batch, containing a primary `name`, optional `biotypes`, and optional `synonyms`.
- **Queued PubTator Object Message**: Durable, self-contained single-entity message representing one valid `PubTator Biological Object Input` placed on the processing queue for sequential consumption.
- **PubTator Batch Acceptance Confirmation**: Immediate response returned upon accepting a PubTator batch submission, containing a confirmation message and `totalObjects` (the exact count of valid entities enqueued).
- **Biological Object**: Core catalog entity representing a biological concept (e.g., protein, gene, ligand) with canonical identifiers, deduplicated `synonyms`, deduplicated `biotypes`, and ontology associations (Gene Ontology and MeSH).

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 100% of PubTator batch submissions return an immediate acceptance confirmation with `totalObjects` matching the exact count of valid entities successfully enqueued, performing 0 catalog queries and 0 external biological lookups during the submission request.
- **SC-002**: Under concurrent multi-batch submission load, at most 1 PubTator biological entity is actively processed at any instant per service instance (0 overlapping concurrent upserts).
- **SC-003**: 100% of valid entities enqueued prior to an unexpected service restart remain durably queued and are processed to completion after the service restarts, with 0 lost entities.
- **SC-004**: 100% of duplicate entity names submitted within the same batch or across overlapping concurrent batches result in a single persisted biological object record with merged synonyms and biotypes and 0 duplicate catalog entries.
- **SC-005**: 100% of fault scenarios (blank entity names, malformed messages, single-entity resolution errors, or ontology service outages) are logged and isolated with 0 infinite redelivery loops and 100% of subsequent valid queued entities completing normally.
- **SC-006**: 100% of existing single-entity resolution behaviors (case-insensitive synonym matching, duplicate prevention for canonically matched entities, and Gene Ontology/MeSH tree triggers for genuinely new entities) pass without regression, and all automated unit and governance checks pass without requiring a live message broker.

## Assumptions

- Migrating the separate pipeline-launch asynchronous workflow to a durable message queue is out of scope for this feature.
- Implementing a custom Dead Letter Queue (DLQ) replay interface or administrative recovery endpoint is out of scope for this iteration; rejecting failed messages with error logging is sufficient.
- Running multiple parallel consumers per service instance is explicitly out of scope; strictly single-message sequential consumption per instance is required to protect catalog storage and external biological providers.
- Upstream PubTator entity extraction, existing biological object resolution workflows, and ontology tree-building services are already in place and remain unchanged in their external contracts.
- Queue connection parameters (host, port, credentials) will be supplied through standard environment configuration aligned with sibling services in the ecosystem.
