# Event: `OrderCreated` (v1)

Published by `order-api` when an order is created.

| | |
| --- | --- |
| Exchange | `orders` (topic) |
| Routing key | `order.created` |
| Content type | `application/json` |
| Message type (AMQP `type` property) | `OrderCreated.v1` |
| Consumers | `payment-worker`, `notification-worker` (see [the topology](../../rabbitmq/README.md)) |

```json
{
  "eventId": "6f1c2b0e-8f7a-4f3e-9b55-2a1d3c4e5f60",
  "occurredAt": "2026-12-02T12:00:00Z",
  "orderId": 42,
  "customer": "ana",
  "amount": 99.9
}
```

| Field | Type | Meaning |
| --- | --- | --- |
| `eventId` | UUID | Unique per event; consumers will use it to discard duplicates (step #3) |
| `occurredAt` | ISO-8601 instant | When the order was created |
| `orderId` | number | The order |
| `customer` | string | Who placed it |
| `amount` | number | Order total |

Each consumer keeps its own copy of this shape and ignores fields it does not know, so new fields can
be added without breaking anyone. Removing or changing a field is a new version (`OrderCreated.v2`).
