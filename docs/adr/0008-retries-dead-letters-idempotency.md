# 0008. Failures and duplicates: broker retry queues, dead-letter queues, idempotent consumers

- **Status:** Accepted
- **Date:** 2026-12-08

## Context

Since [ADR 0006](0006-messaging-model.md), workers acknowledge a message after processing it
(at-least-once delivery). That left two gaps:

- **A message that fails goes straight back to the queue.** It is delivered again at once, fails again,
  and loops (a hot loop). RabbitMQ 4 quorum queues stop it after 20 deliveries by dropping the message
  without a trace, because no dead-letter target exists. A message that cannot even be read (bad JSON) is
  dropped by Spring on the first delivery. Either way an order may never be charged, and nobody knows.
- **A message can arrive twice.** If the worker charges an order and crashes before acknowledging, the
  broker delivers it again; a producer that retries a publish sends a second event for the same order.
  `payments.order_id` was a plain index, so each copy was charged.

Exactly-once delivery between two systems (the broker and a database) is not achievable: "processed"
and "acknowledged" are two separate writes and a crash can fall between them. The usual answer is
at-least-once delivery plus consumers that make a repeat harmless ("effectively once").

Failures come in two kinds: **transient** ones (a provider or database briefly unavailable) that a later
attempt can fix, and **permanent** ones (an unreadable message, a request that will always be refused)
that no retry will fix.

## Options considered

Retries:

1. **Requeue at once** (the previous behavior) — no setup, but a failing message loops at full speed,
   blocks its consumer and, on quorum queues, ends up silently dropped.
2. **Retry in memory** (Spring retry around the listener) — a few lines of configuration and backoff
   out of the box, but the consumer sits idle while it waits (with prefetch 1 the whole queue stops),
   and the attempt count is lost if the worker restarts.
3. **Retry through the broker** (chosen) — a rejected message is dead-lettered to a `<queue>.retry`
   queue with a TTL; when it expires the message returns to its queue. The consumer is free while the
   message waits, the wait survives restarts, the broker counts the attempts (`x-death`), and every
   step is visible in the management UI. Costs one queue per consumer queue and a few policies.
   - *Fixed delay* (chosen) vs *exponential backoff*: backoff needs one retry queue per delay (e.g.
     1 s, 10 s, 1 min) or a delayed-message plugin. Not needed at this scale.
4. **Quorum queue delivery limit with a dead-letter exchange** — the broker counts redeliveries and
   dead-letters after N, with no code. But redeliveries are immediate (still a hot loop, just bounded),
   and it cannot tell a transient failure from a permanent one.

Deduplication:

1. **By event id** (a table of processed `eventId`s, an "inbox") — generic, works for any event. Misses
   a duplicate that a producer published with a new event id.
2. **By business key** (chosen for payments) — a unique `order_id` in the payments table: the rule
   "one payment per order" is the deduplication. Catches every kind of duplicate, and the database
   enforces it even when two replicas race.
3. **None** (chosen for notifications) — sending an email cannot share a transaction with anything;
   a repeated email is acceptable, a missing one is not.

## Decision

- Every consumer queue `<queue>` gets a **retry queue** `<queue>.retry` (2 s TTL, then back to `<queue>`)
  and a **dead-letter queue** `<queue>.dlq`, through the exchanges `orders.retry` and
  `orders.dead-letter`. Dead-letter settings are **policies** in
  [`rabbitmq/definitions.json`](../../rabbitmq/definitions.json), with **at-least-once** dead-lettering
  ([topology](../../rabbitmq/README.md#when-a-message-fails)).
- Workers wrap every delivery in `RetryOrPark`: a failure is **rejected for retry** until the third
  attempt (counted from `x-death`), then **parked** in the DLQ with the reason in `x-exception-message`.
  An unreadable message is parked at once. Parking waits for the broker's confirm before acknowledging
  the original. The class is copied in each worker rather than shared as a library, like the event
  records.
- `payment-worker` is an **idempotent consumer**: it skips an order that is already charged, and
  `payments.order_id` is **unique**, so a copy that gets past the check is refused by the database and
  acknowledged without charging. A real payment provider would also receive the order id as its
  idempotency key, so two copies charged at the same moment become one charge on its side.
- `notification-worker` stays **at-least-once** without deduplication.

## Consequences

- Measured ([results](../results/03-idempotency-retries-dlq.md)), same input on `v0.5.1` and on this
  version (100 orders, 10 duplicated events, 1 malformed message): orders charged twice 10 → 0, messages
  lost 1 → 0; the 30 orders with a transient failure were all charged on their second attempt, and the
  two that could not succeed (a poison order, the malformed message) were parked in the DLQ with their
  history.
- A transient failure costs a few seconds instead of a lost order; a permanent one ends in a queue a
  person can inspect, instead of disappearing.
- **A DLQ is only useful if someone looks at it.** Alerting on its depth (step #6, observability) and a
  way to move fixed messages back (a "redrive", today by hand in the management UI) are part of the
  deal.
- Retries break ordering: a message that waits in the retry queue is processed after newer ones. Orders
  are independent today; events of the same order that must stay in order (step #5, sagas) will need
  more than this.
- Three attempts 2 s apart cover blips of a few seconds. A longer outage of the payment provider would
  park many messages; the fix then is backoff and circuit breakers (step #7, resilience), and a redrive.
- Still open: storing an order and publishing its event are two separate writes, so an event can be
  lost before it reaches the broker (outbox pattern: step #4).
