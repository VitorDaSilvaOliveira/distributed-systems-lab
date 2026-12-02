<!-- translation-of: README.md sha:89cd19399a1a56a7e977e8c5bc4b5f1e87e00662 (update with: scripts/translations.sh sync) -->
# distributed-systems-lab

[English](README.md) | [Português](README.pt-BR.md) | **Español**

[![CI](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/actions/workflows/ci.yml/badge.svg)](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/actions/workflows/ci.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
![Java 25](https://img.shields.io/badge/Java-25-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2-6DB33F)

Laboratorio práctico de conceptos avanzados de backend y DevOps, construido un concepto a la vez sobre una pequeña plataforma de pedidos.
Cada paso se documenta en un [Architecture Decision Record](docs/adr/) (registro de decisión de arquitectura) y se explica en una publicación de LinkedIn de la serie **"Do conceito à prática"** (en portugués: "Del concepto a la práctica").

> La versión en inglés es la referencia. Los ADR y las guías de contribución están en inglés.

## Arquitectura

```mermaid
flowchart LR
    client([Cliente]) -->|HTTP| api[order-api]
    api -->|OrderCreated| ex{{exchange: orders}}
    ex -->|order.created| qp[(payment.order-created)]
    ex -->|order.created| qn[(notification.order-created)]
    qp --> pay[payment-worker × N]
    qn --> notif[notification-worker]
```

Cada pedido se publica una vez y se copia a una cola por servicio consumidor (pub/sub); las réplicas de un servicio se reparten su cola (competing consumers). Topología: [rabbitmq/](rabbitmq/README.md); evento: [OrderCreated](docs/events/order-created.md).

## Hoja de ruta

| # | Concepto | Estado | ADR | Publicación |
| --- | --- | --- | --- | --- |
| 0 | Flujo de entrega y salvaguardas del repositorio | ✅ | [0004](docs/adr/0004-delivery-workflow.md) | [#0](https://lnkd.in/p/dg9x8d_k) |
| 1 | Imágenes de contenedor ligeras, seguras y verificables | ✅ | [0005](docs/adr/0005-container-image-strategy.md) | [#1](https://lnkd.in/p/dGm8hzYh) |
| 2 | Colas vs. pub/sub | ✅ | [0006](docs/adr/0006-messaging-model.md) | [#2](https://lnkd.in/p/dpUt5nvm) |
| 3 | Idempotencia, reintentos y DLQ | ⏳ | — | — |
| 4 | Patrón outbox | ⏳ | — | — |
| 5 | Sagas y compensaciones | ⏳ | — | — |
| 6 | Observabilidad con OpenTelemetry | ⏳ | — | — |
| 7 | Resiliencia: timeouts, circuit breakers, backpressure | ⏳ | — | — |
| 8 | Kubernetes en producción | ⏳ | — | — |
| 9 | GitOps y entrega progresiva | ⏳ | — | — |
| 10 | Infraestructura como código y platform engineering | ⏳ | — | — |

## Ejecutar en local

Requisitos: Docker. (Java 25 solo si quieres ejecutarlo fuera de contenedores.)

```bash
docker compose up --build -d                              # RabbitMQ + los tres servicios
curl -X POST localhost:8080/orders -H "Content-Type: application/json" -d '{"customer":"ana","amount":99.9}'
docker compose logs payment-worker notification-worker    # el pedido se cobró y se notificó
docker compose up -d --scale payment-worker=2             # dos réplicas se reparten la cola de pagos
scripts/demo-messaging.sh                                 # colas vs. pub/sub, medido
```

Panel de RabbitMQ: <http://localhost:15672> (`lab` / `lab`, solo local). Cada servicio también se publica
en GitHub Container Registry con SBOM y procedencia ([docs/releasing.md](docs/releasing.md#container-image)).

Compilar y probar sin Docker:

```bash
cd order-api          # o payment-worker, notification-worker
./mvnw verify          # compila, prueba, verifica el formato y genera la cobertura
./mvnw spotless:apply  # corrige el formato
```

## Estructura del repositorio

```
order-api/            API HTTP: crea pedidos y publica OrderCreated
payment-worker/       consumidor: cobra los pedidos (simulado)
notification-worker/  consumidor: notifica a los clientes (simulado)
rabbitmq/             topología de mensajería (exchanges, colas, bindings)
k6/                   pruebas de carga
scripts/              herramientas del repositorio
docs/adr/             registros de decisiones de arquitectura
docs/events/          contratos de los eventos
docs/results/         resultados medidos de cada paso
.github/              workflows de CI, plantillas, Dependabot
```

## Cómo contribuir

Consulta [CONTRIBUTING.md](CONTRIBUTING.md) (en inglés). Los commits siguen [Conventional Commits](https://www.conventionalcommits.org/).

## Licencia

[MIT](LICENSE)
