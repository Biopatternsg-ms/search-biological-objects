# Research: Biological Object Resolution Refactoring (Chain of Responsibility & `local_*` Naming)

**Feature**: `007-biological-object-chain-refactoring`  
**Date**: 2026-12-18  
**Spec**: [spec.md](spec.md)

## Research Decisions

### 1. Stateless Chain of Responsibility Injection in Quarkus ArC

- **Decision**: Replace `ChainResponsibility` (`setNext`/`getNext`) and the 7-parameter `BiologicalObjectSearch` constructor with a stateless `BiologicalObjectChainHandler` interface and CDI `@All List<BiologicalObjectChainHandler>` injection in `BiologicalObjectSearch`, sorted once in the constructor into an immutable list (`Comparator.comparingInt(BiologicalObjectChainHandler::order)`).
- **Rationale**:
  - Quarkus ArC (`io.quarkus.arc.All`) natively injects all beans implementing an interface as a `List<T>`, keeping `BiologicalObjectSearch`'s constructor at **1 parameter** (compliant with Constitution Principle IV's max-3-parameters rule).
  - Sorting into an immutable `List` during construction eliminates all mutable `next` references on `@ApplicationScoped` beans, guaranteeing thread safety under concurrent requests and avoiding `NullPointerException` when reaching the end of the chain.
  - `io.quarkus.arc.All` is permitted by `ArchitectureLayerTest.applicationLayerFrameworkIsolationTest` (which forbids only `jakarta.ws.rs..`, `io.quarkus.mongodb..`, and `org.bson..` in `com.biopatternsg.application..`).
  - Plain JUnit 5 unit tests can instantiate `new BiologicalObjectSearch(List.of(...))` directly without requiring a CDI container.
- **Alternatives Considered**:
  - *Keep manual constructor injection of all 6 handlers*: Violates Constitution Principle IV (max 3 parameters) and forces `BiologicalObjectSearch` to change whenever a handler is added or removed.
  - *`jakarta.enterprise.inject.Instance<BiologicalObjectChainHandler>`*: Standard CDI, but requires iterating/streaming `Instance` on each call or converting in constructor and is less ergonomic to mock in unit tests than `@All List<BiologicalObjectChainHandler>`.

### 2. Handler Ordering & Scope Filtering (`ALL` vs. `LOCAL_ONLY`)

- **Decision**: Introduce package-private enum `BiologicalObjectSearchScope` (`ALL`, `LOCAL_ONLY`) and give `BiologicalObjectChainHandler` three methods: `int order()`, `boolean supports(BiologicalObjectSearchScope scope)`, and `Optional<BiologicalObject> handle(BiologicalObjectConfig config)`.
- **Rationale**:
  - Fixed numeric priorities (`10`: `LocalUniprot`, `20`: `LocalHgnc`, `30`: `LocalSymbol`, `40`: `ExternalUniprot`, `50`: `ExternalHgnc`, `60`: `ExternalSymbol`) make execution order explicit, deterministic, and independent of CDI discovery order.
  - Local handlers return `true` for both `ALL` and `LOCAL_ONLY`; external handlers return `scope == BiologicalObjectSearchScope.ALL`.
  - Unifies `request(BiologicalObjectConfig)` (`scope = ALL`, with centralized symbol-only fallback on miss) and `findByTypeAndValue(String type, String value)` (`scope = LOCAL_ONLY`, returning `null` on miss with zero external API calls).
- **Alternatives Considered**:
  - *Separate lists for local and external handlers*: Requires two CDI qualifiers and two constructor parameters, adding boilerplate without improving clarity over a single ordered list with `supports(scope)`.
  - *Keeping Strategy (`BuildBiologicalObjectStrategy` + `BiologicalObjectContext`) for `findByTypeAndValue`*: Rejected because it duplicates handler wiring and violates the single-pattern goal of `REQ-BO-ARCH-07`.

### 3. Enum Refactoring (`BiologicalObjectEnum`) & `local_*` Naming

- **Decision**: Rename `USER_UNIPROT_ID("user_uniprot")`, `USER_HGNC_ID("user_hgnc")`, `USER_SYMBOL("user_symbol")` to `LOCAL_UNIPROT_ID("local_uniprot")`, `LOCAL_HGNC_ID("local_hgnc")`, `LOCAL_SYMBOL("local_symbol")`, keep `UNIPROT_ID("uniprot")`, `HGNC_ID("hgnc")`, `SYMBOL("symbol")`, rename the loop variable from `headerEnum` to `entry`, and expose `Optional<BiologicalObjectEnum> fromValue(String value)` (or `Optional<BiologicalObjectEnum> getValue(String value)`).
- **Rationale**:
  - Returning `Optional<BiologicalObjectEnum>` eliminates null-return hazards and integrates cleanly with `.orElseThrow(() -> new ApiException(GeneralError.BAD_REQUEST, 400, ...))` inside `BiologicalObjectSearch.findByTypeAndValue(...)`.
  - Mapping `LOCAL_UNIPROT_ID`/`UNIPROT_ID` → `uniprotId`, `LOCAL_HGNC_ID`/`HGNC_ID` → `hgncId`, `LOCAL_SYMBOL`/`SYMBOL` → `symbol` inside `BiologicalObjectSearch` via a private helper method keeps `findByTypeAndValue` concise and single-responsibility.
- **Alternatives Considered**:
  - *Keeping `BiologicalObjectEnum.getValue` returning `null`*: Rejected because returning `Optional` is safer and explicitly recommended in `REQ-BO-ARCH-07` §3.1.

### 4. Shared External Enrichment Consolidation

- **Decision**: Extract `ExternalBiologicalObjectEnricher` as a package-private `@ApplicationScoped` helper (or stateless utility helper taking `HGNCRepository`/`UniprotRepository` via constructor injection) in `com.biopatternsg.application.services.impl.biological_object_strategy`, containing `formatHgncInformation`, `formatUniprotInformation`, `enrichWithUniprot`, `enrichWithHgnc`, and `buildGeneOntology`.
- **Rationale**:
  - Eliminates verbatim duplication of `formatHGNCInformation`, `addUniprotInformation`, and `addGOCodes` between `BiologicalObjectByHgncId` and `BiologicalObjectBySymbol`, and centralizes `GeneOntology` construction shared with `BiologicalObjectByUniprotId`.
  - Fixes the missing `biologicalObject.setGeneFamilies(hgncResponse.getGeneFamilies())` in `enrichWithHgnc` (UniProt resolution path).
  - Centralizes null-safety (`hgncResponse == null`, `uniprotResponse == null`, `uniprotId == null || uniprotId.isBlank()`) in one well-tested place.
  - Note on `ArchitectureLayerTest`: Because `ExternalBiologicalObjectEnricher` resides in `application.services.impl.biological_object_strategy` (not `..mappers..`), it is unaffected by `staticMappersShouldBeStatelessFinalUtilityClassesTest` and can safely be `@ApplicationScoped` with constructor-injected `HGNCRepository` and `UniprotRepository` (2 parameters, compliant with Constitution Principle IV).
- **Alternatives Considered**:
  - *Abstract base class for external handlers*: Creates inheritance coupling and forces subclasses to pass repository dependencies through `super(...)`. Composition via `ExternalBiologicalObjectEnricher` is cleaner, easier to unit test, and aligns with Clean Code principles.

### 5. Null/Blank Validation & Logging Consistency

- **Decision**: Guard `isBlank` (`value == null || value.isBlank()`) in all 6 handlers before invoking repositories, validate `config == null` in `BiologicalObjectSearch.request(...)` (throwing `ApiException(GeneralError.BAD_REQUEST, 400, ...)`), and add `@Slf4j` logging in `BiologicalObjectBySymbol` matching `BiologicalObjectByHgncId` and `BiologicalObjectByUniprotId`.
- **Rationale**:
  - Prevents unnecessary repository calls for whitespace-only inputs (`"   "`), eliminates silent exception swallowing in `BiologicalObjectBySymbol`, and ensures consistent observability across all external resolution failures.
- **Alternatives Considered**:
  - *Letting exceptions propagate out of external handlers*: Rejected because mid-chain resilience is a core requirement—if UniProt or HGNC fails transiently, subsequent handlers or the symbol-only fallback must still complete the pipeline.
