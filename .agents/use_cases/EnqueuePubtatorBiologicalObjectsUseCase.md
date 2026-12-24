# EnqueuePubtatorBiologicalObjectsUseCase

## 1. Business Problem and Purpose
Downstream literature-mining pipelines (e.g., PubTator entity extraction) submit batches of biological entities (`name`, optional `biotypes`, optional `synonyms`). Executing database queries, external biological lookups, and ontology builds concurrently across multiple HTTP batches overloads MongoDB and external APIs and risks losing in-flight work on restarts. `EnqueuePubtatorBiologicalObjectsUseCase` validates each incoming entity and publishes every valid `PubtatorBiologicalObject` as an individual durable RabbitMQ message so the HTTP endpoint responds immediately (`202 Accepted`) while downstream resolution is serialized safely through the queue.

## 2. Contracts
- **Inbound Port:** `com.biopatternsg.domain.port.in.EnqueuePubtatorBiologicalObjects`
  - `int execute(List<PubtatorBiologicalObject> pubtatorObjects)`
- **Outbound Port:** `com.biopatternsg.domain.port.out.messaging.PubtatorObjectQueuePublisher`
  - `void publish(PubtatorBiologicalObject pubtatorObject)`
- **Delivery Adapter:** `BiologicalObjectController` (`POST /biological-object/pubtator`).
- **Outbound Messaging Adapter:** `RabbitMqPubtatorQueueAdapter` (`infrastructure.adapters.out.messaging.RabbitMqPubtatorQueueAdapter`) emitting `PubtatorObjectMessage` to channel `pubtator-objects-out` (`exchange-pubtator-objects` / routing key `pubtator-objects-queue`).

## 3. Execution Flow
1. `BiologicalObjectController` maps `List<PubtatorBiologicalObjectRequest>` to `List<PubtatorBiologicalObject>` using `BiologicalObjectDtoMapper.pubtatorRequestListToModels(...)`.
2. `BiologicalObjectController` invokes `EnqueuePubtatorBiologicalObjects.execute(pubtatorObjects)`.
3. If `pubtatorObjects` is `null` or empty, `EnqueuePubtatorBiologicalObjectsUseCase` returns `0` immediately without publishing any messages.
4. For each `PubtatorBiologicalObject` in the list:
   - If the item is `null` or its `name` is `null`/blank, logs a warning and increments `skipped`.
   - Otherwise, calls `pubtatorObjectQueuePublisher.publish(item)`:
     - On success, increments `enqueued`.
     - On publishing failure, logs the error, increments `failed`, and continues attempting the remaining items in the batch.
5. Logs a structured summary (`received`, `enqueued`, `skipped`, `failed`) and returns `enqueued`.
6. `BiologicalObjectController` returns `202 Accepted` with `PubtatorObjectsAcceptedResponse("PubTator biological objects queued for processing", enqueuedCount)`.

## 4. Sequence Diagram
```mermaid
sequenceDiagram
    participant Client as Caller (Pipeline / PubTator)
    participant C as BiologicalObjectController
    participant UC as EnqueuePubtatorBiologicalObjectsUseCase
    participant Pub as RabbitMqPubtatorQueueAdapter
    participant MQ as RabbitMQ (pubtator-objects-queue)

    Client->>C: POST /biological-object/pubtator (List)
    C->>UC: execute(pubtatorObjects)
    alt Null or empty list
        UC-->>C: 0
    else Non-empty list
        loop For each PubtatorBiologicalObject
            alt Null item or blank name
                UC->>UC: log warning & skipped++
            else Valid item
                UC->>Pub: publish(item)
                Pub->>MQ: send JSON message (1 per object)
                alt Publish succeeded
                    UC->>UC: enqueued++
                else Publish failed
                    UC->>UC: log error & failed++
                end
            end
        end
        UC->>UC: log structured summary
        UC-->>C: enqueuedCount
    end
    C-->>Client: 202 Accepted (PubtatorObjectsAcceptedResponse)
```

## 5. Exceptions and Failure Scenarios
- **Null or empty batch:** Returns `0` immediately with zero messages published; controller returns `202 Accepted` with `totalObjects: 0`.
- **Null or blank item `name`:** Logged as a warning, counted as `skipped`, and excluded from `totalObjects`.
- **Mid-batch RabbitMQ publishing failure:** Logged per failed item, counted as `failed`, excluded from `totalObjects`, and remaining valid items in the batch continue to be attempted.
