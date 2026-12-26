# Quickstart & Validation Guide: Upsert Biological Objects from PubTator

**Feature**: `009-upsert-pubtator-objects`  
**Contract**: [contracts/pubtator-upsert-api.yaml](contracts/pubtator-upsert-api.yaml)  
**Data Model**: [data-model.md](data-model.md)

## Prerequisites

- Java 21 and Maven Wrapper (`./mvnw`)
- Local or accessible MongoDB instance (for live Quarkus dev/runtime verification; unit & governance tests run without external services)

## 1. Compile & Run Governance Gates

Verify compilation, ArchUnit hexagonal layer/naming/mapper rules, and use-case documentation governance:

```bash
./mvnw clean compile
./mvnw test -Dtest=ArchitectureLayerTest,DocumentationGovernanceTest
```

**Expected outcome**: Zero compilation errors and 100% passing architectural and documentation governance tests.

## 2. Run Feature Unit Tests

Execute the targeted unit test suite covering domain `biotypes` normalization, persistence/delivery mappers, case-insensitive repository query, controller `202 Accepted` dispatch, async context propagation, use case, and service orchestration:

```bash
./mvnw test -Dtest=BiologicalObjectTest,PersistenceMappersTest,BiologicalObjectDtoMapperTest,BiologicalObjectRepositoryAdapterTest,BiologicalObjectControllerTest,AsyncPubtatorObjectsDispatcherTest,UpsertPubtatorBiologicalObjectsUseCaseTest,PubtatorBiologicalObjectServiceImplTest
```

**Expected outcome**: All unit tests pass, confirming:
- `addBiotypes` trims, uppercases, ignores null/blank values, and deduplicates case-insensitively.
- `POST /biological-object/pubtator` returns `202 Accepted` with `PubtatorObjectsAcceptedResponse`.
- Empty batches return `202 Accepted` with `totalObjects: 0` without spawning background work.
- Local case-insensitive synonym matches update missing synonyms/biotypes without calling `BiologicalObjectSearchService` or `OntologiesService`.
- Unmatched entities resolve via `BiologicalObjectSearchService.request(...)`; existing local objects (`id != null`) are updated in place without duplicates; new objects (`id == null`) are saved and trigger Gene Ontology and MeSH tree builds.
- Blank-name items, intra-batch duplicates, and ontology failures are isolated without crashing the batch.

## 3. Full Regression Test Suite

```bash
./mvnw test
```

**Expected outcome**: All existing and new tests pass with zero regressions.

## 4. End-to-End Smoke Test (Local Quarkus Dev Mode)

Start the service locally:

```bash
./mvnw quarkus:dev
```

Submit a PubTator batch per [contracts/pubtator-upsert-api.yaml](contracts/pubtator-upsert-api.yaml):

```bash
curl -i -X POST http://localhost:8080/biological-object/pubtator \
  -H "Content-Type: application/json" \
  -d '[
    {"biotypes": ["ligand"], "name": "CHOLESTEROL", "synonyms": ["CHOLESTEROL"]},
    {"biotypes": ["PROTEIN"], "name": "CYP11A1", "synonyms": ["CYP11A1", "CYTOCHROME P450SCC"]}
  ]'
```

**Expected outcome**:
- Immediate `HTTP/1.1 202 Accepted` with JSON body `{"message":"PubTator biological objects processing started","totalObjects":2}`.
- Structured start and completion logs showing `received=2`, along with `created`, `updated`, `skipped`, and `failed` counts.
- Subsequent `GET /biological-object/search/symbol/CYP11A1` includes `"biotypes": ["PROTEIN"]` in the detailed response.
