# Quickstart Validation Guide: Remove Unused Knowledge Base Service Outbound Client

**Feature**: `013-remove-unused-kb-client`  
**Contract Reference**: [cleanup-scope-contract.md](contracts/cleanup-scope-contract.md)  
**Data Model Reference**: [data-model.md](data-model.md)

## Prerequisites

- JDK 21 (`JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64` or equivalent)
- Maven Wrapper (`./mvnw`)

## Validation Scenarios

### 1. Verify Zero Remaining References to Removed Components
Run a grep audit across `src/`, `README.md`, and `.agents/`:

```bash
grep -rn "KnowledgeBaseServiceRepository\|KnowledgeBaseServiceAdapter\|QueryKnowledgeBaseService\|KnowledgeBaseServiceHttpClient\|PipelineSynonym\|UnmatchedSynonymService\|KNOWLEDGE_BASE_SERVICE_URL\|knowledge-base-service-api" \
  src/ README.md .agents/
```

**Expected outcome**: Zero matches (exit code `1`).

### 2. Verify Active Integrations Remain Intact
Check `src/main/resources/application.properties`:
- `config-and-control-api/mp-rest/url` and `ontologies-api/mp-rest/url` remain intact.
- `mp.messaging.incoming.pubtator-objects-in.*` (`exchange-pubtator-objects`, `pubtator-objects-queue`, `max-outstanding-messages=1`) remains intact.

### 3. Compile & Execute Full Test Suite + Governance Gates

```bash
JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./mvnw clean compile
JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./mvnw test
```

**Expected outcome**:
- Clean compilation with zero errors.
- `ArchitectureLayerTest`, `DocumentationGovernanceTest`, PubTator consumer/service tests, and all remaining unit tests pass with `0` failures and `0` errors.
