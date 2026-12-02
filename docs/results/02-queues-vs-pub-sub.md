# Step #2 results: queues vs. pub/sub

The platform after step #2:

```
                                     routing key        queue                          consumer
                                   ┌─ order.created ──► payment.order-created ──────► payment-worker (1..N replicas)
order-api ──► exchange "orders" ───┤
              (topic)              └─ order.created ──► notification.order-created ─► notification-worker
```

- **Pub/sub between services**: one exchange, one queue per consuming service, so every service gets
  every order ([topology](../../rabbitmq/README.md)).
- **A queue inside a service**: the replicas of a service consume the same queue and split its messages.

Payment and email are simulated (200 ms and 50 ms of waiting, then a log line), so the numbers show the
messaging, not a real gateway.

## How to reproduce

```bash
scripts/demo-messaging.sh report.md     # ORDERS=100 by default
```

The script ([`scripts/demo-messaging.sh`](../../scripts/demo-messaging.sh)) starts the platform from
scratch with `docker compose` for each scenario, creates the orders through the API, and counts what each
worker logged and what is waiting in each queue (from `rabbitmqctl`, without the management UI's delay).

## Results (2026-12-02, Docker Desktop)

| | 1. One replica of each | 2. Two payment-worker replicas | 3. notification-worker down |
| --- | --- | --- | --- |
| Orders created | 100 | 100 | 100 |
| Charged by payment-worker | 100 | 100 (50 + 50) | 100 |
| Charged twice | 0 | 0 | 0 |
| Time to charge every order | 21.6 s | 11.4 s | 21.8 s |
| Notified by notification-worker | 100 | 100 | 100 (after restart) |
| Waiting in notification.order-created while it was down | — | — | 100 |
| Time to catch up after restart | — | — | 11.4 s |

Measured at commit `7fa7aa6`: Docker 29.10.1 on Docker Desktop, 8 CPUs. Simulated work: payment 200 ms,
email 50 ms, one message at a time per replica (prefetch 1).

## What the numbers say

- **Pub/sub: one event, every service.** Each order was published once and reached both services.
  Neither knows the other exists, and `order-api` does not know either of them: adding a third consumer
  is a new queue and binding in [`definitions.json`](../../rabbitmq/definitions.json), with no change to
  `order-api`.
- **Queue: one message, one replica.** With two `payment-worker` replicas the 100 orders split 50 / 50
  and none was charged twice. The time to charge everything halved (21.6 → 11.4 s): scaling a consumer is
  adding replicas to the same queue. The even split comes from `prefetch: 1`; with Spring's default
  (250), the first replica to connect would grab most of the queue.
- **The queue is a buffer.** With `notification-worker` stopped, orders kept being created and charged
  at the same pace (21.8 s); 100 notifications waited in their queue and were all delivered after the
  restart. A slow or broken consumer does not slow down or break the producer, nor the other consumers.
- **What this does not solve yet**:
  - a message that keeps failing returns to the queue forever (retries and dead letters: step #3);
  - a message delivered twice would be processed twice (idempotency: step #3);
  - if RabbitMQ is down when an order is created, the order is stored and its event is lost: saving and
    publishing are two separate writes (outbox pattern: step #4).
