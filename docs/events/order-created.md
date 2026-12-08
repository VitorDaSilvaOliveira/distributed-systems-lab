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
| `eventId` | UUID | Unique per event: the same value means the same event delivered again |
| `occurredAt` | ISO-8601 instant | When the order was created |
| `orderId` | number | The order |
| `customer` | string | Who placed it |
| `amount` | number | Order total |

Each consumer keeps its own copy of this shape and ignores fields it does not know, so new fields can
be added without breaking anyone. Removing or changing a field is a new version (`OrderCreated.v2`).

## Delivery

At least once: a consumer may receive the same event more than once (a redelivery after a crash, a
retry, the producer publishing again), so every consumer must be idempotent
([ADR 0008](../adr/0008-retries-dead-letters-idempotency.md)):

| Consumer | Duplicate handling |
| --- | --- |
| `payment-worker` | By `orderId`, the business key: one payment per order, enforced by a unique column. It also catches a duplicate published with a new `eventId` |
| `notification-worker` | None on purpose: a repeated email is accepted, a missing one is not |
