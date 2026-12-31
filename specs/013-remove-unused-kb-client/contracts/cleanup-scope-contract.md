# Cleanup Scope Contract: Remove Unused Knowledge Base Outbound Integration

**Feature**: `013-remove-unused-kb-client`  
**Coordinated With**: `REQ-KBS-CLEANUP-01`

## 1. Removed Outbound HTTP Contract

- **Configuration Property Removed (`src/main/resources/application.properties`):**
  - `knowledge-base-service-api/mp-rest/url=${KNOWLEDGE_BASE_SERVICE_URL:http://knowledge-base-service:8080}`
- **Removed Outbound Client Endpoint:**
  - `GET /knowledge-base/synonyms/{pipelineId}` (`KnowledgeBaseServiceHttpClient`)

## 2. Files Scheduled for Deletion

### Production (`src/main/java/com/biopatternsg/`)
1. `domain/port/out/external_repositories/KnowledgeBaseServiceRepository.java`
2. `infrastructure/adapters/out/external_repositories/KnowledgeBaseServiceAdapter.java`
3. `infrastructure/internal_services/QueryKnowledgeBaseService.java`
4. `infrastructure/internal_services/impl/QueryKnowledgeBaseServiceImpl.java`
5. `infrastructure/clients/internal_clients/KnowledgeBaseServiceHttpClient.java`
6. `domain/models/PipelineSynonym.java`
7. `infrastructure/dtos/PipelineSynonymDTO.java`
8. `application/services/UnmatchedSynonymService.java`
9. `application/services/impl/UnmatchedSynonymServiceImpl.java`

### Tests (`src/test/java/com/biopatternsg/`)
1. `infrastructure/adapters/out/external_repositories/KnowledgeBaseServiceAdapterTest.java`
2. `infrastructure/internal_services/impl/QueryKnowledgeBaseServiceImplTest.java`

## 3. Preserved Active Contracts (Must Remain Untouched)

- **RabbitMQ Inbound Consumer (`pubtator-objects-in`):** `exchange-pubtator-objects`, `pubtator-objects-queue`, `max-outstanding-messages=1`, `PubtatorObjectQueueConsumer`, `ProcessPubtatorBiologicalObjectUseCase`.
- **Internal HTTP Clients:** `config-and-control-api` and `ontologies-api`.
- **Inbound REST Endpoints:** All routes exposed by `BiologicalObjectController`, `ComplexController`, `PipelineController`, `TranscriptionFactorController`, and `BlatController`.
