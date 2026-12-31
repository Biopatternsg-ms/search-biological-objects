# Outbound Integration Contract: Knowledge Base Service

**Feature**: `012-rename-knowledge-base-service`  
**Coordinated With**: `REQ-KBS-RENAME-01` (`services/knowledge-base-service`)

## 1. Configuration Contract (`src/main/resources/application.properties`)

| Property Key | Environment Variable | Default Value |
|---|---|---|
| `knowledge-base-service-api/mp-rest/url` | `KNOWLEDGE_BASE_SERVICE_URL` | `http://knowledge-base-service:8080` |

Removed legacy property:
- `pubmed-integration-api/mp-rest/url=${PUBMED-INTEGRATION:http://pubmed-integration:8080}`

## 2. Outbound HTTP Contract (`KnowledgeBaseServiceHttpClient`)

- **Client Annotation**: `@RegisterRestClient(configKey = "knowledge-base-service-api")`
- **Method & Path**: `GET /knowledge-base/synonyms/{pipelineId}`
- **Parameters**:
  - Path: `pipelineId` (`String`, required)
  - Query: `page` (`int`)
  - Query: `size` (`int`)
- **Response (`200 OK`, `application/json`)**:
  ```json
  {
    "items": [
      {
        "name": "CYP7A1",
        "synonyms": ["CYP7A1", "CP7A"]
      }
    ],
    "totalItems": 1,
    "totalPages": 1,
    "currentPage": 0,
    "size": 20
  }
  ```

## 3. Hexagonal Type Rename Matrix

| Layer | Legacy Type | New Type |
|---|---|---|
| Domain Outbound Port | `com.biopatternsg.domain.port.out.external_repositories.PubmedIntegrationRepository` | `com.biopatternsg.domain.port.out.external_repositories.KnowledgeBaseServiceRepository` |
| Infrastructure REST Client | `com.biopatternsg.infrastructure.clients.internal_clients.PubmedIntegrationHttpClient` | `com.biopatternsg.infrastructure.clients.internal_clients.KnowledgeBaseServiceHttpClient` |
| Infrastructure Wrapper Interface | `com.biopatternsg.infrastructure.internal_services.QueryPubmedIntegration` | `com.biopatternsg.infrastructure.internal_services.QueryKnowledgeBaseService` |
| Infrastructure Wrapper Impl | `com.biopatternsg.infrastructure.internal_services.impl.QueryPubmedIntegrationImpl` | `com.biopatternsg.infrastructure.internal_services.impl.QueryKnowledgeBaseServiceImpl` |
| Infrastructure Outbound Adapter | `com.biopatternsg.infrastructure.adapters.out.external_repositories.PubmedIntegrationAdapter` | `com.biopatternsg.infrastructure.adapters.out.external_repositories.KnowledgeBaseServiceAdapter` |

## 4. Explicitly Unchanged Contracts

- **RabbitMQ PubTator Consumer (`pubtator-objects-in`):** `exchange-pubtator-objects`, `pubtator-objects-queue`, `max-outstanding-messages=1`, `PubtatorObjectQueueConsumer`, `ProcessPubtatorBiologicalObjectUseCase`.
- **Inbound REST Controllers:** All endpoints in `BiologicalObjectController`, `ComplexController`, `PipelineController`, `TranscriptionFactorController`, and `BlatController`.
- **External HGNC DTO:** `Docs.java` `@JsonProperty("pubmed_id")`.
