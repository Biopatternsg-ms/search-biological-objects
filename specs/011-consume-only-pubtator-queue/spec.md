# Feature Specification: Consumer-Only PubTator Biological Object Queue Processing

**Feature Branch**: `011-consume-only-pubtator-queue`

**Created**: 2026-12-24

**Status**: Draft

**Input**: User description: "/speckit-specify basado en /home/yacson/Proyectos/biopatternsg-ms/SDD/biological-objects/11-consume-only-pubtator-rabbitmq-queue"

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Preserve Strictly Sequential Single-Object Queue Consumption (Priority: P1) 🎯 MVP

As a service operator running the biological object catalog,
I want the service to continue consuming PubTator biological entities directly from the shared durable processing queue strictly one entity at a time while preserving all existing deduplication, external resolution, duplicate-prevention, and ontology-enrichment rules,
So that entities published directly by the upstream literature-mining service are enriched and persisted reliably without overloading catalog storage or external biological data providers.

**Why this priority**: Preserving uninterrupted, strictly sequential consumption of externally published PubTator entities is the sole operational responsibility of this service in the decoupled messaging flow.

**Independent Test**: Can be fully tested by delivering valid PubTator entity messages to the consumer (covering local synonym matches, canonical matches to existing catalog records, and genuinely new entities) and verifying that each entity is processed strictly one at a time with zero regressions in deduplication, merging, or ontology enrichment.

**Acceptance Scenarios**:

1. **Given** an upstream literature-mining service publishes a valid PubTator biological entity message (containing `name`, optional `biotypes`, and optional `synonyms`) onto the shared durable queue, **When** the service consumes the message, **Then** the consumer processes strictly one entity at a time and executes the complete local synonym lookup, external resolution fallback, duplicate prevention, and ontology-enrichment workflow without regression.
2. **Given** a consumed entity whose `name` matches one or more existing local biological objects case-insensitively, **When** processing runs, **Then** missing incoming synonyms and biotypes are merged into each matched record without triggering external lookups or ontology tree builds.
3. **Given** a consumed entity with no local synonym match that resolves externally to a brand-new biological object, **When** processing runs, **Then** incoming synonyms and biotypes are merged, the entity is persisted as a new record, and Gene Ontology and MeSH tree builds are triggered with fault isolation.

---

### User Story 2 - Remove Redundant Batch Submission & Queue Producer Capabilities (Priority: P1)

As a platform maintainer,
I want the redundant direct batch-submission entry point, enqueuing workflow, outbound queue publishing capability, and associated configuration and dead artifacts to be completely removed from the service,
So that the service has a single clear consumer-only responsibility with no unused interfaces, duplicate publishing paths, or orphan code.

**Why this priority**: Now that the upstream literature-mining service publishes directly to the shared queue, keeping a redundant submission entry point and producer channel creates unnecessary attack surface, configuration overhead, and maintenance burden.

**Independent Test**: Can be fully tested by verifying that the legacy batch-submission entry point and outbound publishing configuration no longer exist, no unused producer/request/response artifacts or dead tests remain, and all other catalog capabilities continue functioning normally.

**Acceptance Scenarios**:

1. **Given** upstream literature-mining publishes directly to the shared durable queue, **When** the service is inspected and built, **Then** the direct PubTator batch-submission entry point, enqueuing workflow, outbound publishing capability, and outgoing queue channel configuration are completely absent.
2. **Given** all producer-side components are removed, **When** the service's remaining catalog lookup, update, and pipeline capabilities are exercised, **Then** 100% of unrelated service endpoints and workflows continue working without disruption.

---

### User Story 3 - Defensive Consumer Validation Against External Producers (Priority: P2)

As a service operator receiving messages from an independent upstream publisher,
I want the queue consumer to defensively validate every incoming message—guarding against null payloads, malformed structures, and missing or blank entity names—and reject/skip invalid messages with clear warning or error logs without crashing or entering infinite retry loops,
So that bad data from an external producer can never stall or crash sequential catalog ingestion.

**Why this priority**: Once publishing moves to a separate upstream service, the consumer can no longer rely on an internal producer to pre-filter blank names or guarantee well-formed payloads.

**Independent Test**: Can be fully tested by feeding (a) a null payload, (b) a malformed payload, (c) a payload with a null or blank entity `name`, and (d) an entity that triggers an unexpected processing error into the consumer, followed by a valid entity—verifying every invalid/failing case is logged and skipped without crashing or stalling subsequent messages.

**Acceptance Scenarios**:

1. **Given** a null payload or a payload whose entity `name` is null or blank arrives from the shared queue, **When** the consumer receives it, **Then** a warning is logged, the entity is skipped without invoking catalog lookups, and the consumer advances immediately to the next queued message.
2. **Given** a malformed message payload or an unexpected runtime error occurs during single-entity processing, **When** the consumer handles it, **Then** the error is logged, the message is rejected/discarded without triggering an infinite redelivery loop, and subsequent valid messages continue processing normally.

---

### User Story 4 - Governance, Documentation & Gateway Alignment (Priority: P3)

As a platform maintainer and operator,
I want all service documentation, architecture diagrams, use-case catalogs, and automated governance checks to reflect the consumer-only design, and to confirm no dangling external gateway route points to the removed submission entry point,
So that operational runbooks, architecture governance, and routing remain accurate and free of obsolete references.

**Why this priority**: Synchronizing documentation and verifying external routing prevents operator confusion, broken gateway routes, and governance test failures.

**Independent Test**: Can be fully tested by running the full automated unit, architecture, and documentation governance test suites (without requiring a live message broker) and verifying zero references remain to the removed submission entry point or outgoing queue channel.

**Acceptance Scenarios**:

1. **Given** producer-side code and tests have been removed, **When** automated verification runs without a live message broker, **Then** 100% of unit, architecture, and documentation governance checks pass with zero violations or orphan documentation files.
2. **Given** an operator consults service documentation and routing configuration, **When** reviewing architecture docs, use-case catalogs, environment setup guides, and gateway routes, **Then** only the consumer-only sequential processing workflow is documented and no dangling gateway route targets the removed submission entry point.

---

### Edge Cases

- **Null or blank entity `name` from an external producer**: Because the internal pre-filtering producer is removed, the consumer MUST explicitly guard against null or blank `name` values (logging a warning and skipping without querying storage or external providers).
- **Null or malformed queued payload**: Unparseable or structurally invalid messages arriving on the queue MUST be logged and discarded without triggering infinite redelivery loops or halting the sequential consumer.
- **Missing optional collections in incoming messages**: Messages omitting `biotypes` or `synonyms` (or passing `null`) MUST normalize cleanly to empty collections without errors.
- **Unexpected processing or ontology failure**: Single-entity resolution/persistence failures and ontology service outages MUST remain isolated so the sequential consumer never deadlocks and persisted records are never rolled back.
- **Isolated automated testing**: Automated unit and governance verification MUST execute cleanly without requiring a live external message broker.
- **Rollout ordering**: Deploying this consumer-only version before the upstream publisher is live would temporarily leave no active submission path; deployment must occur after the upstream service is publishing directly to the shared queue.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: System MUST preserve the strictly sequential single-object queue consumer (processing at most one PubTator biological entity in flight at a time per service instance) bound to the shared durable queue contract (`name`, optional `biotypes`, optional `synonyms`).
- **FR-002**: System MUST preserve the complete single-entity biological resolution, deduplication, `synonyms`/`biotypes` merging, canonical duplicate prevention, and fault-tolerant Gene Ontology & MeSH ontology-enrichment workflow for every valid consumed entity.
- **FR-003**: System MUST remove the direct PubTator batch-submission entry point from the service's external interface.
- **FR-004**: System MUST remove the PubTator enqueuing workflow, outbound queue publishing port and adapter, outgoing queue channel configuration, and any request/response or mapping structures exclusively used by the removed batch-submission entry point.
- **FR-005**: System MUST defensively validate every consumed message against null payloads, malformed structures, and null or blank entity `name` values—logging a warning or error and skipping/rejecting invalid messages without crashing or entering infinite redelivery loops.
- **FR-006**: System MUST remove obsolete unit tests and documentation exclusively covering the removed batch-submission and producer capabilities while retaining comprehensive unit tests for the consumer, single-entity processing workflow, and message-to-domain mapping.
- **FR-007**: System MUST synchronize service architecture documentation, use-case catalog, and operator setup guides to reflect the consumer-only queue design and remove all references to the retired batch-submission entry point and outgoing queue channel.
- **FR-008**: System MUST execute all automated unit, architecture, and documentation governance checks cleanly without requiring a live message broker.
- **FR-009**: System rollout verification MUST confirm no dangling API gateway route continues pointing to the removed PubTator batch-submission entry point.

### Key Entities *(include if feature involves data)*

- **Queued PubTator Object Message**: Durable, single-entity message published by the upstream literature-mining service and consumed sequentially by this service, containing `name`, optional `biotypes`, and optional `synonyms`.
- **PubTator Biological Object**: Internal domain representation of a single consumed PubTator entity passed into the sequential resolution and upsert workflow.
- **Biological Object**: Core catalog entity representing a biological concept (gene, protein, ligand, etc.) updated or created with merged `synonyms`, normalized `biotypes`, and ontology links (Gene Ontology and MeSH).

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 100% of direct batch-submission and outbound queue-publishing capabilities, configurations, orphan structures, and dead tests are removed from the service, leaving 0 remaining references to the retired submission entry point or outgoing queue channel.
- **SC-002**: 100% of valid PubTator biological entity messages delivered to the shared durable queue continue to be processed strictly one at a time with 0 regressions across local synonym matching, external resolution, duplicate prevention, and Gene Ontology/MeSH ontology triggers.
- **SC-003**: 100% of defensive validation scenarios (null payload, malformed payload, null/blank `name`, and unexpected processing errors) are logged and isolated with 0 crashes, 0 infinite redelivery loops, and 100% of subsequent valid messages completing normally.
- **SC-004**: 100% of automated unit, architecture, and documentation governance tests pass with 0 errors and 0 live message broker dependencies.
- **SC-005**: 0 dangling gateway routes remain targeting the removed PubTator batch-submission entry point.

## Assumptions

- The upstream literature-mining service is responsible for publishing individual PubTator biological entity messages directly to the shared durable queue using the agreed message payload format (`name`, `biotypes`, `synonyms`).
- Deployment of this consumer-only change will occur **after** the upstream literature-mining service is live and publishing directly to the shared queue, ensuring zero dropped entities during rollout.
- The separate asynchronous pipeline-launch workflow and all non-PubTator biological object catalog endpoints are unaffected and remain out of scope for removal.
- Implementing a custom Dead Letter Queue (DLQ) replay interface or multi-consumer parallel processing per instance remains out of scope.
