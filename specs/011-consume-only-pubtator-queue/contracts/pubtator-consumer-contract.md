# Interface Contracts: Consumer-Only PubTator Queue Processing

**Feature**: `011-consume-only-pubtator-queue`  
**Date**: 2026-12-24

## 1. Preserved RabbitMQ Consumer Contract

Aligned with `pubmed-integration`'s outgoing channel (`REQ-PUBMED-FEAT-02`):

| Property | Value |
|----------|-------|
| Connector | `smallrye-rabbitmq` |
| Incoming Channel | `pubtator-objects-in` |
| Exchange | `exchange-pubtator-objects` (`durable = true`) |
| Queue | `pubtator-objects-queue` (`durable = true`) |
| Routing Keys | `pubtator-objects-queue` |
| Concurrency | `max-inflight-messages = 1` + `@Blocking` (ordered = `true`) + `@ActivateRequestContext` |
| Failure Strategy | `reject` (plus defensive `try/catch` and blank-name guard in `PubtatorObjectQueueConsumer`) |

### Consumed JSON Payload (`PubtatorObjectMessage`)

```json
{
  "name": "CYP7A1",
  "biotypes": ["GENE", "PROTEIN"],
  "synonyms": ["CYP7A1", "CP7A"]
}
```

## 2. Preserved Hexagonal Inbound Port

### `com.biopatternsg.domain.port.in.ProcessPubtatorBiologicalObject`
```java
public interface ProcessPubtatorBiologicalObject {
    void execute(PubtatorBiologicalObject pubtatorObject);
}
```

## 3. Retired Contracts (Removed)

- **HTTP Endpoint**: `POST /biological-object/pubtator` (removed from `BiologicalObjectController`)
- **RabbitMQ Outgoing Channel**: `mp.messaging.outgoing.pubtator-objects-out.*` (removed from `application.properties`)
- **Inbound Port**: `com.biopatternsg.domain.port.in.EnqueuePubtatorBiologicalObjects` (deleted)
- **Outbound Port**: `com.biopatternsg.domain.port.out.messaging.PubtatorObjectQueuePublisher` (deleted)
