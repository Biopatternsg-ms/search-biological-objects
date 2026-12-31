# Quickstart Validation Guide: Rename PubMed Integration to Knowledge Base Service

**Feature**: `012-rename-knowledge-base-service`  
**Contract Reference**: [knowledge-base-client-contract.md](contracts/knowledge-base-client-contract.md)  
**Data Model Reference**: [data-model.md](data-model.md)

## Prerequisites

- JDK 21 (`JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64` or equivalent)
- Maven Wrapper (`./mvnw`)

## Validation Scenarios

### 1. Verify Zero Obsolete `pubmed-integration` References
Run a case-insensitive search across source code, tests, `README.md`, and `.agents/`:

```bash
grep -rni "pubmed-integration\|PUBMED-INTEGRATION\|PubmedIntegration\|QueryPubmedIntegration\|/pubmed/synonyms" \
  src/ README.md .agents/
```

**Expected outcome**: Zero matches (exit code `1`).  
Confirm external HGNC metadata remains intact:

```bash
grep -rn 'pubmed_id' src/main/java/com/biopatternsg/infrastructure/external_services/dtos/hgnc/fetch/Docs.java
```

**Expected outcome**: Line `@JsonProperty("pubmed_id") List<Integer> pubmedId,` is still present.

### 2. Verify Configuration Property & Unchanged RabbitMQ Consumer
Inspect `src/main/resources/application.properties`:
- Contains `knowledge-base-service-api/mp-rest/url=${KNOWLEDGE_BASE_SERVICE_URL:http://knowledge-base-service:8080}`.
- Retains `pubtator-objects-in` (`exchange-pubtator-objects`, `pubtator-objects-queue`, `max-outstanding-messages=1`) unchanged.

### 3. Compile & Execute Full Test Suite + Governance Gates

```bash
JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./mvnw clean compile
JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./mvnw test
```

**Expected outcome**:
- Clean compilation with zero errors.
- `KnowledgeBaseServiceAdapterTest` and `QueryKnowledgeBaseServiceImplTest` pass (confirming `@RegisterRestClient(configKey = "knowledge-base-service-api")`, `@Path("/knowledge-base/synonyms/{pipelineId}")`, delegation, and DTO-to-domain pagination mapping).
- `ArchitectureLayerTest` passes with zero violations.
- `DocumentationGovernanceTest` passes with zero violations.
- Full test suite finishes with `0` failures and `0` errors.

### 4. Optional Live Smoke Test (Coordinated with `knowledge-base-service`)
When running alongside `knowledge-base-service`:

```bash
export KNOWLEDGE_BASE_SERVICE_URL="http://localhost:8081"
JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./mvnw quarkus:dev
```

Confirm startup resolves `knowledge-base-service-api/mp-rest/url` cleanly without missing configuration warnings.
