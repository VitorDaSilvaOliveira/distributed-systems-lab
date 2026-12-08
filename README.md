# distributed-systems-lab

**English** | [Português](README.pt-BR.md) | [Español](README.es.md)

[![CI](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/actions/workflows/ci.yml/badge.svg)](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/actions/workflows/ci.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
![Java 25](https://img.shields.io/badge/Java-25-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2-6DB33F)

Hands-on lab of advanced backend and DevOps concepts, built one concept at a time on top of a small order platform.
Each step is documented as an [Architecture Decision Record](docs/adr/) and explained in a LinkedIn post of the series **"Do conceito à prática"**.

## Architecture

```mermaid
flowchart LR
    client([Client]) -->|HTTP /api/orders| gw[gateway]
    gw -->|lb://order-api| api[order-api × N]
    api --> pg[(PostgreSQL)]
    api -->|OrderCreated| ex{{exchange: orders}}
    ex -->|order.created| qp[(payment.order-created)]
    ex -->|order.created| qn[(notification.order-created)]
    qp --> pay[payment-worker × N]
    pay -.->|fails: retry in 2 s| rq[(payment.order-created.retry)]
    rq -.-> qp
    pay -.->|gives up| dlq[(payment.order-created.dlq)]
    pay --> my[(MySQL)]
    qn --> notif[notification-worker]
    cfg[config-server] -.->|settings| gw & api & pay & notif
    reg[discovery-server] -.->|instances| gw
```

Clients only see the gateway, which load-balances over the `order-api` instances registered in Eureka; every service gets its settings from the config server and owns its database (orders in PostgreSQL, payments in MySQL) ([ADR 0007](docs/adr/0007-spring-cloud-platform.md)). Every order is published once and copied to one queue per consuming service (pub/sub); the replicas of a service share its queue (competing consumers). A message that fails is retried through a retry queue and parked in a dead-letter queue when it will not succeed, and a repeated order is never charged twice (idempotent consumer) ([ADR 0008](docs/adr/0008-retries-dead-letters-idempotency.md)). Topology: [rabbitmq/](rabbitmq/README.md); event: [OrderCreated](docs/events/order-created.md).

## Roadmap

| # | Concept | Status | ADR | Post |
| --- | --- | --- | --- | --- |
| 0 | Delivery workflow and repository guardrails | ✅ | [0004](docs/adr/0004-delivery-workflow.md) | [#0](https://lnkd.in/p/dg9x8d_k) |
| 1 | Lean, secure and verifiable container images | ✅ | [0005](docs/adr/0005-container-image-strategy.md) | [#1](https://lnkd.in/p/dGm8hzYh) |
| 2 | Queues vs. pub/sub | ✅ | [0006](docs/adr/0006-messaging-model.md) | [#2](https://lnkd.in/p/dpUt5nvm) |
| 2+ | Spring Cloud platform (gateway, config, registry), database per service, Kubernetes manifests | ✅ | [0007](docs/adr/0007-spring-cloud-platform.md) | — |
| 3 | Idempotency, retries and DLQ | ✅ | [0008](docs/adr/0008-retries-dead-letters-idempotency.md) | — |
| 4 | Outbox pattern | ⏳ | — | — |
| 5 | Sagas and compensations | ⏳ | — | — |
| 6 | Observability with OpenTelemetry | ⏳ | — | — |
| 7 | Resilience: timeouts, circuit breakers, backpressure | ⏳ | — | — |
| 8 | Kubernetes in production | ⏳ | — | — |
| 9 | GitOps and progressive delivery | ⏳ | — | — |
| 10 | Infrastructure as code and platform engineering | ⏳ | — | — |

## Running locally

Requirements: Docker. (Java 25 only if you want to run outside containers.)

```bash
docker compose up --build -d                              # brokers, databases, Spring Cloud and the services
curl -X POST localhost:8080/api/orders -H "Content-Type: application/json" -d '{"customer":"ana","amount":99.9}'
docker compose logs payment-worker notification-worker    # the order was charged and notified
docker compose up -d --scale payment-worker=2             # two replicas share the payment queue
docker compose up -d --scale order-api=2                  # the gateway spreads requests over both
scripts/demo-messaging.sh                                 # queues vs. pub/sub, measured
scripts/demo-failures.sh                                  # retries, DLQ and duplicates, measured
```

RabbitMQ management UI: <http://localhost:15672> (`lab` / `lab`, local only). Eureka dashboard: <http://localhost:8761>. Every service is also
published to GitHub Container Registry with an SBOM and provenance ([docs/releasing.md](docs/releasing.md#container-image)).

On Kubernetes (kind), the same platform with two `order-api` replicas, checked end to end:

```bash
scripts/kind-up.sh                # cluster, images, k8s/ manifests, test orders through the gateway
kind delete cluster --name dsl    # remove it
```

Build and test without Docker (the repository tests start PostgreSQL/MySQL with Testcontainers, so they need Docker):

```bash
cd order-api          # or any other service folder
./mvnw verify          # compile, test, format check, coverage report
./mvnw spotless:apply  # fix formatting
```

## Repository layout

```
gateway/              single entry point (Spring Cloud Gateway)
config-server/        configuration of every service (Spring Cloud Config)
discovery-server/     service registry (Eureka)
order-api/            HTTP API: stores orders (PostgreSQL), publishes OrderCreated
payment-worker/       consumer: charges orders (simulated), stores payments (MySQL)
notification-worker/  consumer: notifies customers (simulated)
rabbitmq/             messaging topology (exchanges, queues, bindings, retry and dead-letter policies)
k6/                   load tests
k8s/                  Kubernetes manifests (kustomize)
scripts/              repository tooling
docs/adr/             architecture decision records
docs/events/          event contracts
docs/results/         measured results of each step
.github/              CI workflows, templates, Dependabot
```

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md). Commits follow [Conventional Commits](https://www.conventionalcommits.org/).

## License

[MIT](LICENSE)
