# Data Model: Rename PubMed Integration to Knowledge Base Service

**Feature**: `012-rename-knowledge-base-service`  
**Date**: 2026-12-30

This feature introduces **no schema changes** to MongoDB collections or domain entities. It preserves the existing paginated pipeline synonym domain and transport models while renaming the outbound integration boundary that produces them.

## Domain Models (Unchanged)

### `PaginatedResult<T>` (`com.biopatternsg.domain.models.PaginatedResult`)
Immutable Java `record` representing a page of domain results:

| Field | Type | Description |
|---|---|---|
| `items` | `List<T>` | Elements returned for the current page (non-null, empty list when absent). |
| `totalItems` | `long` | Total matching records across all pages. |
| `totalPages` | `int` | Total number of available pages. |
| `currentPage` | `int` | Current page index. |
| `size` | `int` | Requested page size. |

### `PipelineSynonym` (`com.biopatternsg.domain.models.PipelineSynonym`)
Immutable Java `record` representing a biological entity name and its associated synonyms extracted for a pipeline:

| Field | Type | Description |
|---|---|---|
| `name` | `String` | Primary entity name. |
| `synonyms` | `List<String>` | Synonym terms associated with the entity. |

## Infrastructure Transport DTOs (Unchanged)

### `PaginatedResultDTO<T>` (`com.biopatternsg.infrastructure.dtos.PaginatedResultDTO`)
Mirrors the JSON pagination envelope returned by `GET /knowledge-base/synonyms/{pipelineId}`:
- `items: List<T>`, `totalItems: long`, `totalPages: int`, `currentPage: int`, `size: int`.

### `PipelineSynonymDTO` (`com.biopatternsg.infrastructure.dtos.PipelineSynonymDTO`)
Mirrors each item in `PaginatedResultDTO.items`:
- `name: String`, `synonyms: List<String>`.

## Mapping & Null-Safety Rules (`KnowledgeBaseServiceAdapter`)

- When `QueryKnowledgeBaseService.getSynonyms(pipelineId, page, size)` returns `null`, `KnowledgeBaseServiceAdapter` returns `new PaginatedResult<>(List.of(), 0L, 0, page, size)` (or handles null `items` safely by mapping to `List.of()`).
- Each `PipelineSynonymDTO` is converted via a single-expression method reference (`this::toPipelineSynonym`) to `PipelineSynonym(synDto.name(), synDto.synonyms())`, adhering to `java-rules.md` Section 2.1.
- No database persistence entities (`BiologicalObjectCollection`, `MinedObjectCollection`) or RabbitMQ payload DTOs (`PubtatorObjectMessage`) are modified.
