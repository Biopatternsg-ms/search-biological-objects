# Quickstart & Validation Guide: PubTator RabbitMQ Queue Processing

**Feature**: `010-pubtator-rabbitmq-queue-processing`  
**References**: [spec.md](spec.md) | [data-model.md](data-model.md) | [pubtator-queue-contract.md](contracts/pubtator-queue-contract.md)

## Prerequisites

- Java 21 & Maven Wrapper (`./mvnw`)
- For local end-to-end runtime testing only (not required for `./mvnw test`):
  - MongoDB (`DB_URL`, `DB_USER`, `DB_PASSWORD`, `DB_NAME`)
  - RabbitMQ (`RABBIT_HOST`, `RABBIT_PORT`, `RABBIT_USER`, `RABBIT_PASSWORD`)

## 1. Automated Verification (No Live RabbitMQ Required)

Run compilation, architecture/governance gates, and the full unit test suite:

```bash
./mvnw clean compile
./mvnw test -Dtest=ArchitectureLayerTest,DocumentationGovernanceTest
./mvnw test
```

**Expected outcomes**:
- Zero compilation errors.
- `ArchitectureLayerTest` passes (strict hexagonal boundaries, `*Adapter` / `*UseCase` / `*Controller` naming, static pure mappers, zero framework leaks in `domain.*`).
- `DocumentationGovernanceTest` passes (`EnqueuePubtatorBiologicalObjectsUseCase.md` and `ProcessPubtatorBiologicalObjectUseCase.md` exist with Mermaid `sequenceDiagram`, indexed in `.agents/use_cases/README.md` and `.agents/architecture.md` Section 5; `UpsertPubtatorBiologicalObjectsUseCase.md` removed).
- All unit tests pass without needing a running RabbitMQ broker.

## 2. End-to-End Runtime Validation Scenarios

With MongoDB and RabbitMQ running and environment variables exported (`RABBIT_HOST`, `RABBIT_PORT`, `RABBIT_USER`, `RABBIT_PASSWORD`), start the service (`./mvnw quarkus:dev`):

1. **Batch Enqueue & Backward-Compatible Response**:
   - Send `POST /biological-object/pubtator` with 2 valid objects and 1 blank-name object.
   - **Expected**: Immediate `202 Accepted` with `totalObjects: 2`; warning logged for blank-name object; 2 individual JSON messages published to `pubtator-objects-queue`; zero synchronous catalog or external lookups during the HTTP call.
2. **Empty Batch**:
   - Send `POST /biological-object/pubtator` with `[]`.
   - **Expected**: Immediate `202 Accepted` with `totalObjects: 0`; 0 messages published.
3. **Sequential Single-Object Consumption & Deduplication**:
   - Observe service logs while the consumer dequeues each message one at a time.
   - **Expected**: Local synonym matches update existing records in place; new entities resolve externally, persist once, and trigger Gene Ontology & MeSH tree builds; duplicate names across concurrent batches produce 0 duplicate catalog entries.
4. **Durability Across Restart**:
   - Stop the service while messages remain in `pubtator-objects-queue` and restart it.
   - **Expected**: Durable queue preserves pending messages and the consumer resumes processing them sequentially on startup.
5. **Fault Isolation**:
   - Publish a malformed JSON payload directly to `pubtator-objects-queue` followed by a valid `PubtatorObjectMessage`.
   - **Expected**: Malformed message is logged and rejected without infinite redelivery; the valid message immediately after it processes normally.
