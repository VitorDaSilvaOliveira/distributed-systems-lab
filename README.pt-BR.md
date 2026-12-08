<!-- translation-of: README.md sha:895196a4e962a6616def8f5737a665de9e93b593 (update with: scripts/translations.sh sync) -->
# distributed-systems-lab

[English](README.md) | **Português** | [Español](README.es.md)

[![CI](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/actions/workflows/ci.yml/badge.svg)](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/actions/workflows/ci.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
![Java 25](https://img.shields.io/badge/Java-25-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2-6DB33F)

Laboratório prático de conceitos avançados de backend e DevOps, construído um conceito por vez sobre uma pequena plataforma de pedidos.
Cada passo é documentado em um [Architecture Decision Record](docs/adr/) (registro de decisão de arquitetura) e explicado em um post no LinkedIn da série **"Do conceito à prática"**.

> A versão em inglês é a referência. Os ADRs e os guias de contribuição estão em inglês.

## Arquitetura

```mermaid
flowchart LR
    client([Cliente]) -->|HTTP /api/orders| gw[gateway]
    gw -->|lb://order-api| api[order-api × N]
    api --> pg[(PostgreSQL)]
    api -->|OrderCreated| ex{{exchange: orders}}
    ex -->|order.created| qp[(payment.order-created)]
    ex -->|order.created| qn[(notification.order-created)]
    qp --> pay[payment-worker × N]
    pay -.->|falha: retry em 2 s| rq[(payment.order-created.retry)]
    rq -.-> qp
    pay -.->|desiste| dlq[(payment.order-created.dlq)]
    pay --> my[(MySQL)]
    qn --> notif[notification-worker]
    cfg[config-server] -.->|configurações| gw & api & pay & notif
    reg[discovery-server] -.->|instâncias| gw
```

O cliente só enxerga o gateway, que distribui a carga entre as instâncias de `order-api` registradas no Eureka; cada serviço busca suas configurações no config server e tem o próprio banco (pedidos no PostgreSQL, pagamentos no MySQL) ([ADR 0007](docs/adr/0007-spring-cloud-platform.md)). Cada pedido é publicado uma vez e copiado para uma fila por serviço consumidor (pub/sub); as réplicas de um serviço dividem a fila dele (competing consumers). Uma mensagem que falha é reprocessada por uma fila de retry e estacionada numa dead-letter queue quando não vai dar certo, e um pedido repetido nunca é cobrado duas vezes (consumidor idempotente) ([ADR 0008](docs/adr/0008-retries-dead-letters-idempotency.md)). Topologia: [rabbitmq/](rabbitmq/README.md); evento: [OrderCreated](docs/events/order-created.md).

## Roadmap

| # | Conceito | Status | ADR | Post |
| --- | --- | --- | --- | --- |
| 0 | Fluxo de entrega e guardrails do repositório | ✅ | [0004](docs/adr/0004-delivery-workflow.md) | [#0](https://lnkd.in/p/dg9x8d_k) |
| 1 | Imagens de container enxutas, seguras e verificáveis | ✅ | [0005](docs/adr/0005-container-image-strategy.md) | [#1](https://lnkd.in/p/dGm8hzYh) |
| 2 | Filas vs. pub/sub | ✅ | [0006](docs/adr/0006-messaging-model.md) | [#2](https://lnkd.in/p/dpUt5nvm) |
| 2+ | Plataforma Spring Cloud (gateway, config, registry), banco por serviço, manifestos Kubernetes | ✅ | [0007](docs/adr/0007-spring-cloud-platform.md) | — |
| 3 | Idempotência, retries e DLQ | ✅ | [0008](docs/adr/0008-retries-dead-letters-idempotency.md) | — |
| 4 | Outbox pattern | ⏳ | — | — |
| 5 | Sagas e compensações | ⏳ | — | — |
| 6 | Observabilidade com OpenTelemetry | ⏳ | — | — |
| 7 | Resiliência: timeouts, circuit breakers, backpressure | ⏳ | — | — |
| 8 | Kubernetes em produção | ⏳ | — | — |
| 9 | GitOps e entrega progressiva | ⏳ | — | — |
| 10 | Infraestrutura como código e platform engineering | ⏳ | — | — |

## Como rodar localmente

Requisitos: Docker. (Java 25 só se quiser rodar fora de containers.)

```bash
docker compose up --build -d                              # broker, bancos, Spring Cloud e os serviços
curl -X POST localhost:8080/api/orders -H "Content-Type: application/json" -d '{"customer":"ana","amount":99.9}'
docker compose logs payment-worker notification-worker    # o pedido foi cobrado e notificado
docker compose up -d --scale payment-worker=2             # duas réplicas dividem a fila de pagamento
docker compose up -d --scale order-api=2                  # o gateway distribui as requisições entre as duas
scripts/demo-messaging.sh                                 # filas vs. pub/sub, medido
scripts/demo-failures.sh                                  # retries, DLQ e duplicatas, medido
```

Painel do RabbitMQ: <http://localhost:15672> (`lab` / `lab`, só local). Painel do Eureka: <http://localhost:8761>. Cada serviço também é publicado
no GitHub Container Registry com SBOM e proveniência ([docs/releasing.md](docs/releasing.md#container-image)).

No Kubernetes (kind), a mesma plataforma com duas réplicas de `order-api`, conferida de ponta a ponta:

```bash
scripts/kind-up.sh                # cluster, imagens, manifestos k8s/, pedidos de teste pelo gateway
kind delete cluster --name dsl    # remove o cluster
```

Build e testes sem Docker (os testes de repositório sobem PostgreSQL/MySQL com Testcontainers, então precisam de Docker):

```bash
cd order-api          # ou a pasta de qualquer outro serviço
./mvnw verify          # compila, testa, verifica formatação e gera cobertura
./mvnw spotless:apply  # corrige a formatação
```

## Estrutura do repositório

```
gateway/              porta de entrada única (Spring Cloud Gateway)
config-server/        configuração de todos os serviços (Spring Cloud Config)
discovery-server/     registro de serviços (Eureka)
order-api/            API HTTP: grava pedidos (PostgreSQL) e publica OrderCreated
payment-worker/       consumidor: cobra os pedidos (simulado) e grava os pagamentos (MySQL)
notification-worker/  consumidor: notifica os clientes (simulado)
rabbitmq/             topologia de mensageria (exchanges, filas, bindings, políticas de retry e dead-letter)
k6/                   testes de carga
k8s/                  manifestos Kubernetes (kustomize)
scripts/              ferramentas do repositório
docs/adr/             registros de decisão de arquitetura
docs/events/          contratos dos eventos
docs/results/         resultados medidos de cada passo
.github/              workflows de CI, templates, Dependabot
```

## Como contribuir

Veja o [CONTRIBUTING.md](CONTRIBUTING.md) (em inglês). Os commits seguem o [Conventional Commits](https://www.conventionalcommits.org/).

## Licença

[MIT](LICENSE)
