# Quickstart Validation Guide: SRI Node Normalization & Name Resolution Enrichment

**Feature**: `008-node-normalization-enrichment`  
**Date**: 2026-12-18  
**References**: [data-model.md](data-model.md) | [sri-external-apis.md](contracts/sri-external-apis.md)

## Prerequisites

- Java 21 JDK (`JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64`)
- Maven Wrapper (`./mvnw`) in `services/search-biological-objects`

## Validation Steps

### 1. Clean Compilation

```bash
./mvnw clean compile
```

**Expected Outcome**: Compiles cleanly with zero errors across domain, application, and infrastructure layers.

### 2. Targeted Unit Tests (Adapters, Mappers & Enrichment Flows)

Run unit tests covering:
- `NodeNormalizationAdapterTest` and `NameResolutionAdapterTest` (CURIE lookups, `{"<curie>": null}`, `[]`, deduplication, fault tolerance)
- `ExternalBiologicalObjectEnricherTest` (Flow A `hgncId` vs `UniProtKB:<uniprotId>` formatting, graceful degradation, single-pass complementary enrichment)
- `NameResolutionFallbackResolverTest` & `BiologicalObjectHandlersTest` & `BiologicalObjectSearchTest` (Flow B Name Resolution fallback, local deduplication, non-recursive Node Normalization, synonym/identifier merging, empty fallback)
- `PersistenceMappersTest` & `BiologicalObjectDtoMapperTest` (`identifiers` mapping)

```bash
./mvnw test -Dtest="*NodeNormalization*Test,*NameResolution*Test,*BiologicalObject*Test,PersistenceMappersTest"
```

**Expected Outcome**: All tests pass with 0 failures and 0 errors.

### 3. Architectural & Documentation Governance Gates

```bash
./mvnw test -Dtest=ArchitectureLayerTest,DocumentationGovernanceTest
```

**Expected Outcome**: Both `ArchitectureLayerTest` (including domain framework isolation, adapter naming `*Adapter`, static mapper finality/private-constructor purity) and `DocumentationGovernanceTest` pass with 0 violations.

### 4. Full Test Suite Verification

```bash
./mvnw test
```

**Expected Outcome**: 100% of unit and governance tests pass with 0 regressions.
