# 0006. Messaging model: pub/sub between services, a queue inside each service

- **Status:** Accepted
- **Date:** 2026-12-02

## Context

When an order is created, other parts of the platform have to act on it: charge the payment and notify
the customer, and later reserve stock, issue invoices, feed reports. Until step #1, `order-api` did
nothing beyond storing the order.

If `order-api` called each of them over HTTP, it would have to know every one of them, wait for all of
them before answering, and fail when any of them is down, even the ones that are not essential (an email
should never block an order). Every new reaction to an order would be a change in `order-api`.

Two delivery semantics are needed at the same time:

- each **service** must get **every** order (payment and notification both care about all of them);
- inside one service, each order must be handled **once**, by whichever replica is free (charging twice
  is worse than not charging).

Payment and email are simulated in this lab (a delay and a log line); the subject is how the messages
flow, not the integrations.

## Options considered

1. **Direct HTTP calls from order-api** — simple and synchronous, but couples `order-api` to every
   consumer, adds their latency to every request and fails the order when any of them fails.
2. **One shared queue for all consumers** — decouples `order-api`, but a queue gives each message to
   *one* consumer: payment and notification would compete for the same orders, and each order would be
   charged *or* notified, not both.
3. **Pub/sub with one queue per consuming service, on RabbitMQ** (chosen) — `order-api` publishes an
   event to a topic exchange; each service has its own queue bound to it, so the broker copies every
   event to every service (pub/sub). The replicas of a service share that service's queue and each
   message goes to one of them (competing consumers). Both semantics are explicit objects in the broker:
   exchanges, queues and bindings.
4. **Kafka topics and consumer groups** — the same two semantics (every consumer group gets every
   event; members of a group split the partitions), plus a durable log that can be replayed. Heavier to
   run, parallelism bounded by the number of partitions, and the distinction between the two models is
   hidden in group and partition settings. Worth revisiting if the platform needs event replay or very
   high throughput.

## Decision

Services communicate asynchronously through **RabbitMQ**:

- A producer publishes **events** (facts, named in the past tense) to a **topic exchange** per domain:
  `OrderCreated.v1` as JSON to `orders` with the routing key `order.created`
  ([contract](../events/order-created.md)). The producer knows the exchange, never the consumers.
- Each consuming service owns **one durable quorum queue per event it handles**, named
  `<service>.<event>` (`payment.order-created`, `notification.order-created`), bound to the exchange.
- Replicas of a service consume its queue with **prefetch 1** and acknowledge after processing.
- The **topology is code**: exchanges, queues and bindings live in
  [`rabbitmq/definitions.json`](../../rabbitmq/definitions.json), loaded by the broker at startup.
  Services do not declare them.
- Each consumer keeps its own copy of the event shape with the fields it needs and ignores unknown
  fields. Adding a field is compatible; changing or removing one is a new event version.

## Consequences

- Measured ([results](../results/02-queues-vs-pub-sub.md)): two `payment-worker` replicas split 100
  orders 50 / 50 with none charged twice, halving the time to charge them (21.6 → 11.4 s); with
  `notification-worker` down, orders kept being created and charged, and the 100 waiting notifications
  were delivered after its restart.
- A new consumer is a new queue and binding in `definitions.json`; `order-api` does not change.
- `order-api` answers before the order is charged or notified: the platform is **eventually
  consistent**, and the order status will have to reflect that (step #5, sagas).
- RabbitMQ is now a dependency of every service and has to be operated (step #8 runs it on Kubernetes).
- Known gaps, each the subject of a later step:
  - a message that keeps failing returns to the queue forever, and a redelivered message is processed
    again (retries, dead-letter queues and idempotent consumers: step #3);
  - storing the order and publishing the event are two separate writes: if the broker is down, the
    event is lost (outbox pattern: step #4).
