# Quickstart Validation Guide: Biological Object Resolution Refactoring

**Feature**: `007-biological-object-chain-refactoring`  
**Date**: 2026-12-18  
**References**: [data-model.md](data-model.md) | [biological-object-search-service.md](contracts/biological-object-search-service.md)

## Prerequisites

- Java 21 JDK
- Maven Wrapper (`./mvnw`) in `services/search-biological-objects`

## Validation Steps

### 1. Clean Compilation

Verify all renamed handlers, stateless chain contracts, and shared enricher compile cleanly and refresh `target/classes`:

```bash
./mvnw clean compile
```

**Expected Outcome**: Build succeeds (`BUILD SUCCESS`) with zero compilation errors and zero references to deleted files (`BuildBiologicalObjectStrategy`, `BiologicalObjectContext`, `ChainResponsibility`, `BiologicalObjectByUser*`).

### 2. Biological Object Strategy Unit Tests

Run the new unit test suite covering priority order, `LOCAL_ONLY` scope isolation, invalid type handling, null external responses, `geneFamilies` enrichment on UniProt lookup, and mid-chain exception resilience:

```bash
./mvnw test -Dtest="com.biopatternsg.application.services.impl.biological_object_strategy.*Test"
```

**Expected Outcome**: All unit tests pass with 0 failures and 0 errors.

### 3. Architectural & Documentation Governance Gates

Run the mandatory ArchUnit and documentation governance tests:

```bash
./mvnw test -Dtest=ArchitectureLayerTest,DocumentationGovernanceTest
```

**Expected Outcome**: Both `ArchitectureLayerTest` and `DocumentationGovernanceTest` pass with 0 violations.

### 4. Full Test Suite Verification

Run the entire test suite to confirm no regressions across Use Cases, Application Services, or Adapters:

```bash
./mvnw test
```

**Expected Outcome**: 100% of tests pass with 0 failures and 0 errors.

### 5. Manual Code & Documentation Hygiene Checks

Confirm that:
- `BuildBiologicalObjectStrategy.java`, `BiologicalObjectContext.java`, `ChainResponsibility.java`, and all `BiologicalObjectByUser*.java` files are deleted.
- Zero mutable `next` fields or `setNext`/`getNext` methods exist in `biological_object_strategy`.
- `BiologicalObjectSearch` implements only `BiologicalObjectSearchService` and its constructor has 1 parameter (`@All List<BiologicalObjectChainHandler>`).
- `.agents/use_cases/FindBiologicalObjectUseCase.md` and `.agents/architecture.md` (Sections 3 and 5) accurately describe the unified Chain of Responsibility and `local_*` types.
