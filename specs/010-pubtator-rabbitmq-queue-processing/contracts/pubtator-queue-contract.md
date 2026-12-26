# Interface Contracts: PubTator Queue-Based Processing

**Feature**: `010-pubtator-rabbitmq-queue-processing`  
**Date**: 2026-12-24

## 1. HTTP REST Contract (Backward-Compatible)

### `POST /biological-object/pubtator`

- **Content-Type**: `application/json`
- **Request Body**: JSON array of `PubtatorBiologicalObjectRequest`
  ```json
  [
    {
      "name": "CHOLESTEROL",
      "biotypes": ["LIGAND"],
      "synonyms": ["CHOLESTEROL", "Cholest-5-en-3-ol"]
    },
    {
      "name": "CYP11A1",
      "biotypes": ["PROTEIN"],
      "synonyms": ["CYP11A1", "P450scc"]
    }
  ]
  ```
- **Response**: `202 Accepted` (`application/json`)
  ```json
  {
    "message": "PubTator biological objects queued for processing",
    "totalObjects": 2
  }
  ```
- **Behavior**:
  - Null or empty array (`[]`) returns `202 Accepted` with `totalObjects: 0` and publishes 0 messages.
  - Items with null or blank `name` are skipped with a warning log and excluded from `totalObjects`.
  - If publishing an individual valid item fails, the failure is logged, remaining valid items are still attempted, and `totalObjects` reflects only the count of successfully enqueued items.
  - Zero MongoDB queries, external API lookups, or ontology calls execute during the HTTP request.

---

## 2. RabbitMQ Messaging Contract

### Topology & Channel Configuration

| Property | Value |
|----------|-------|
| Exchange Name | `exchange-pubtator-objects` (durable: `true`) |
| Queue Name | `pubtator-objects-queue` (durable: `true`) |
| Routing Key | `pubtator-objects-queue` |
| Outgoing Channel | `pubtator-objects-out` (`smallrye-rabbitmq`) |
| Incoming Channel | `pubtator-objects-in` (`smallrye-rabbitmq`) |
| Consumer Concurrency | `max-inflight-messages=1` + `@Blocking` (ordered = `true`) |
| Failure Strategy | `reject` (plus defensive `try/catch` in consumer) |

### Message Payload Schema (1 Message = 1 Biological Object)

```json
{
  "name": "CHOLESTEROL",
  "biotypes": ["LIGAND"],
  "synonyms": ["CHOLESTEROL", "Cholest-5-en-3-ol"]
}
```

---

## 3. Hexagonal Port Contracts

### Inbound Port: `com.biopatternsg.domain.port.in.EnqueuePubtatorBiologicalObjects`
```java
public interface EnqueuePubtatorBiologicalObjects {
    int execute(List<PubtatorBiologicalObject> pubtatorObjects);
}
```

### Inbound Port: `com.biopatternsg.domain.port.in.ProcessPubtatorBiologicalObject`
```java
public interface ProcessPubtatorBiologicalObject {
    void execute(PubtatorBiologicalObject pubtatorObject);
}
```

### Outbound Port: `com.biopatternsg.domain.port.out.messaging.PubtatorObjectQueuePublisher`
```java
public interface PubtatorObjectQueuePublisher {
    void publish(PubtatorBiologicalObject pubtatorObject);
}
```
