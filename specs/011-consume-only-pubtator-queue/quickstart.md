# Quickstart & Validation Guide: Consumer-Only PubTator Queue Processing

**Feature**: `011-consume-only-pubtator-queue`  
**References**: [spec.md](spec.md) | [data-model.md](data-model.md) | [pubtator-consumer-contract.md](contracts/pubtator-consumer-contract.md)

## Prerequisites

- JDK 21 (`JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64`) & Maven Wrapper (`./mvnw`)
- Deployment prerequisite: `pubmed-integration` (`REQ-PUBMED-FEAT-02`) MUST be live and publishing directly to `exchange-pubtator-objects` before deploying this consumer-only release.

## 1. Automated Verification (No Live RabbitMQ Required)

```bash
JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./mvnw clean compile
JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./mvnw test -Dtest=ArchitectureLayerTest,DocumentationGovernanceTest
JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./mvnw test
```

**Expected outcomes**:
- Zero compilation errors.
- `ArchitectureLayerTest` passes (strict hexagonal boundaries, naming, static pure mappers).
- `DocumentationGovernanceTest` passes (no orphan `EnqueuePubtatorBiologicalObjectsUseCase.md`; `ProcessPubtatorBiologicalObjectUseCase.md` indexed in `.agents/use_cases/README.md` and `.agents/architecture.md` Section 5).
- All remaining unit tests pass with 0 failures and 0 live broker dependencies.

## 2. Cleanliness & Gateway Verification

- Confirm zero references remain in `src/`, `.agents/`, and `README.md` to `POST /biological-object/pubtator`, `pubtator-objects-out`, `EnqueuePubtatorBiologicalObjects`, `PubtatorObjectQueuePublisher`, `RabbitMqPubtatorQueueAdapter`, `PubtatorBiologicalObjectRequest`, or `PubtatorObjectsAcceptedResponse`.
- Confirm `services/krakend-gateway/krakend.json` contains no dangling route pointing to `/biological-object/pubtator`.

## 3. Runtime Smoke Check (With RabbitMQ & MongoDB)

Publish a `PubtatorObjectMessage` directly to `exchange-pubtator-objects` with routing key `pubtator-objects-queue`:
- Valid payload (`name: "CYP7A1"`, `biotypes: ["GENE", "PROTEIN"]`, `synonyms: ["CYP7A1", "CP7A"]`) is consumed sequentially (`max-inflight-messages=1`) and upserted in MongoDB.
- Blank-name or malformed payload is logged and skipped/rejected without stalling subsequent valid messages.
