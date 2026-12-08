# RabbitMQ topology

The whole messaging topology of the lab lives in [`definitions.json`](definitions.json), loaded by the
broker at startup ([`rabbitmq.conf`](rabbitmq.conf)). Services only publish to an exchange or consume
from a queue; none of them declares exchanges, queues or bindings.

```
                                     routing key        queue                          consumer
                                   ┌─ order.created ──► payment.order-created ──────► payment-worker (1..N replicas)
order-api ──► exchange "orders" ───┤
              (topic)              └─ order.created ──► notification.order-created ─► notification-worker
```

- **Pub/sub between services:** one exchange, one queue per consuming service. Every `OrderCreated`
  event is copied to both queues, so each service gets every order. A new consumer is a new queue and
  binding here; `order-api` does not change.
- **Queue inside a service:** the replicas of a service consume the same queue and share its messages
  (competing consumers). Two `payment-worker` replicas split the orders; each order is charged once.
- **Quorum queues:** replicated, durable queues, the RabbitMQ 4 default for data that must not be lost.
  This lab runs a single node, so they only add durability here.

## When a message fails

Every consumer queue has two companions, so a failing message is neither retried in a hot loop nor lost
([ADR 0008](../docs/adr/0008-retries-dead-letters-idempotency.md)). For `payment.order-created`:

```
orders ──► payment.order-created ──► payment-worker
                  ▲                       │ fails
                  │                       ├─ attempt < 3 ─► reject ─► orders.retry ─► payment.order-created.retry
                  │                       │                                                      │
                  └───────────────────────┼───── after 2 s (TTL), via the default exchange ──────┘
                                          │
                                          └─ attempt 3, or unreadable ─► orders.dead-letter ─► payment.order-created.dlq
```

| Piece | What it does | Declared as |
| --- | --- | --- |
| `orders.retry` | Receives what a consumer rejects. The queue's own name is the routing key, so only that queue gets the message back | Exchange + policies `payment-retry`, `notification-retry` |
| `<queue>.retry` | Holds the message for 2 s, then dead-letters it back to `<queue>` (the default exchange routes by queue name) | Queue + policy `retry-delay` |
| `orders.dead-letter` | Receives what a consumer gives up on, with the reason in the `x-exception-message` header | Exchange |
| `<queue>.dlq` | Messages that will not succeed on their own: they wait for a person to inspect, fix and move them back | Queue |

- **The broker counts the attempts.** Each trip adds to the message's `x-death` header (queue, reason,
  count); the worker reads it to know which attempt it is on. Nothing is kept in the worker's memory, so
  a restart or another replica continues the count.
- **Policies, not queue arguments.** Retry and dead-letter settings are policies, so they can change (a
  longer delay, another exchange) without deleting and recreating the queues.
- **At-least-once dead-lettering.** Quorum queues move a dead-lettered message only once the target queue
  has it (`dead-letter-strategy: at-least-once`, which requires `overflow: reject-publish`). The worker
  does the same when it parks a message: it waits for the broker's confirm before acking the original.
- **Fixed delay.** Every retry waits 2 s. Exponential backoff would need one retry queue per delay
  (e.g. 1 s, 10 s, 1 min); not needed at this scale.

## Local access

| What | Where |
| --- | --- |
| AMQP | `localhost:5672` |
| Management UI | <http://localhost:15672> |
| User / password | `lab` / `lab` |

The credentials are for this local lab only: the password is stored as a salted SHA-256 hash in
`definitions.json`, and nothing outside `docker compose` uses it.
