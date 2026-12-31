# Data Model: Remove Unused Knowledge Base Service Outbound Client

**Feature**: `013-remove-unused-kb-client`  
**Date**: 2026-12-31

This feature introduces **no new entities** and **no MongoDB schema changes**. It removes two orphaned synonym transfer models tied exclusively to the retired outbound HTTP lookup.

## Removed Models

| Model | Package | Reason for Removal |
|---|---|---|
| `PipelineSynonym` | `com.biopatternsg.domain.models` | Only used as the return element type of `KnowledgeBaseServiceRepository.getSynonyms(...)`. |
| `PipelineSynonymDTO` | `com.biopatternsg.infrastructure.dtos` | Only used as the transport payload of `KnowledgeBaseServiceHttpClient.getSynonyms(...)`. |

## Unchanged Models

- All active domain models (`BiologicalObject`, `MinedObject`, `Complex`, `TranscriptionFactor`, `PubtatorBiologicalObject`, `GeneOntology`, `PipelineConfig`, etc.) remain unchanged.
- All MongoDB collections (`BiologicalObjectCollection`, `MinedObjectCollection`) and RabbitMQ DTOs (`PubtatorObjectMessage`) remain unchanged.
- Generic pagination records (`PaginatedResult`, `PaginatedResultDTO`) remain unchanged.
