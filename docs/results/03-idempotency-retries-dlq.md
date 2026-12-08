# Step #3 results: idempotency, retries and DLQ

The platform after step #3, for each consumer queue (here `payment.order-created`):

```
orders ──► payment.order-created ──► payment-worker ──► MySQL (order_id unique: one payment per order)
                  ▲                       │ fails
                  │                       ├─ attempt < 3 ─► orders.retry ─► payment.order-created.retry
                  └──── after 2 s (TTL) ──┼──────────────────────────────────────────────────────┘
                                          └─ attempt 3, or unreadable ─► orders.dead-letter ─► payment.order-created.dlq
```

- **Retry through the broker**: a failed message waits 2 s in a retry queue and comes back; the broker
  counts the attempts ([topology](../../rabbitmq/README.md#when-a-message-fails)).
- **Dead-letter queue**: after the third attempt, or at once if it cannot be read, the message is parked
  with the reason, instead of looping or disappearing.
- **Idempotent consumer**: an order already charged is acknowledged without charging again.

Payment and email are simulated. To make failures happen on purpose, the simulated gateway fails once
for customers named `flaky-…` (a transient failure) and every time for `poison` (a message that will
never succeed).

## How to reproduce

```bash
scripts/demo-failures.sh report.md     # ORDERS=100 FLAKY=30 DUPLICATES=10 BEFORE=v0.5.1 by default
```

The script ([`scripts/demo-failures.sh`](../../scripts/demo-failures.sh)) sends the same input to two
versions of the platform, each started from scratch with `docker compose`:

- 100 orders through the gateway: 30 from `flaky-…` customers, 1 from `poison`, 69 regular;
- 10 of those orders published again with a new event id, as a producer that retries a publish would;
- 1 malformed message (not JSON).

The first run is release `v0.5.1` (before this step), built from a temporary git worktree; the second
is the current code. After each run the script waits for every queue to drain, then counts payments in
MySQL, log lines of each worker and messages in each DLQ.

## Results (2026-12-08, Docker Desktop)

| Input: 100 orders, 10 duplicated events, 1 malformed message | v0.5.1 (before) | v0.6.0 (after) |
| --- | --- | --- |
| Payments recorded | 110 | 99 |
| Orders charged twice | 10 | 0 |
| Duplicates recognized and ignored | 0 | 10 |
| Failed attempts sent to retry | 0 | 32 |
| Flaky orders charged after a retry (of 30) | — (no simulated failures) | 30 |
| Messages parked in `payment.order-created.dlq` | — (no DLQ) | 2 |
| Messages lost | 1 | 0 |
| Notifications sent (duplicates included: at-least-once) | 110 | 110 |
| Messages parked in `notification.order-created.dlq` | — (no DLQ) | 1 |
| Time until every queue was empty | 32.0 s | 43.0 s |

Measured at commit `bddf7e3` against `v0.5.1`: Docker 29.10.1 on Docker Desktop, 8 CPUs. Simulated work:
payment 200 ms, email 50 ms, one replica each, one message at a time (prefetch 1). Retries: 3 attempts,
2 s apart.

## What the numbers say

- **Duplicates: 10 orders charged twice → 0.** Before, every copy of an event was a new payment. Now the
  10 repeated orders were recognized and acknowledged without charging, and `payments.order_id` is
  unique, so even two copies handled at the same moment cannot both be recorded. The key is the order,
  not the event: these duplicates had new event ids and were still caught.
- **Every message is accounted for: 1 lost → 0.** Before, the malformed message was dropped by the
  consumer without a trace. Now each of the 111 messages that reached the payment queue ended as a
  payment (99), an ignored duplicate (10) or a parked message (2: `poison` and the malformed one).
- **Transient failures cost seconds, not orders.** The 30 flaky orders failed once, waited 2 s in the
  retry queue and were charged on the second attempt. `poison` failed 3 times (32 retries = 30 + 2) and
  was parked with its full history: `x-death` lists each trip between the queue and the retry queue,
  and `x-exception-message` the last error.
- **The consumer never stopped.** While a message waited in the retry queue, `payment-worker` kept
  charging the others. The extra 11 s to drain everything is the failures themselves: each of the 32
  failed attempts still took the 200 ms of a payment (6.4 s), and `poison`, the last order, spent its
  two 2 s waits with nothing else left to do. With in-memory retries and prefetch 1, every one of those
  waits would have blocked the whole queue.
- **Notifications stay at-least-once on purpose.** `notification-worker` sent 110 emails for 100 orders,
  one per copy received: a repeated email is accepted, a missing one is not. Its DLQ caught the
  malformed message too.
- **What this does not solve yet**:
  - nobody is told that a DLQ has messages: alerting on its depth is observability (step #6), and moving
    fixed messages back (a "redrive") is manual, in the management UI;
  - three attempts 2 s apart cover blips of a few seconds; a longer outage would park many messages
    (backoff and circuit breakers: step #7);
  - if RabbitMQ is down when an order is created, the order is stored and its event is lost: saving and
    publishing are two separate writes (outbox pattern: step #4).
