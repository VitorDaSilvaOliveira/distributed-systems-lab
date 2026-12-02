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

## Local access

| What | Where |
| --- | --- |
| AMQP | `localhost:5672` |
| Management UI | <http://localhost:15672> |
| User / password | `lab` / `lab` |

The credentials are for this local lab only: the password is stored as a salted SHA-256 hash in
`definitions.json`, and nothing outside `docker compose` uses it.
