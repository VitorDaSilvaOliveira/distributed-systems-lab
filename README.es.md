<!-- translation-of: README.md sha:895196a4e962a6616def8f5737a665de9e93b593 (update with: scripts/translations.sh sync) -->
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
    client([Cliente]) -->|HTTP /api/orders| gw[gateway]
    gw -->|lb://order-api| api[order-api × N]
    api --> pg[(PostgreSQL)]
    api -->|OrderCreated| ex{{exchange: orders}}
    ex -->|order.created| qp[(payment.order-created)]
    ex -->|order.created| qn[(notification.order-created)]
    qp --> pay[payment-worker × N]
    pay -.->|falla: reintento en 2 s| rq[(payment.order-created.retry)]
    rq -.-> qp
    pay -.->|se rinde| dlq[(payment.order-created.dlq)]
    pay --> my[(MySQL)]
    qn --> notif[notification-worker]
    cfg[config-server] -.->|configuración| gw & api & pay & notif
    reg[discovery-server] -.->|instancias| gw
```

El cliente solo ve el gateway, que reparte la carga entre las instancias de `order-api` registradas en Eureka; cada servicio obtiene su configuración del config server y tiene su propia base de datos (pedidos en PostgreSQL, pagos en MySQL) ([ADR 0007](docs/adr/0007-spring-cloud-platform.md)). Cada pedido se publica una vez y se copia a una cola por servicio consumidor (pub/sub); las réplicas de un servicio se reparten su cola (competing consumers). Un mensaje que falla se reintenta a través de una cola de reintentos y se aparca en una dead-letter queue cuando no va a salir bien, y un pedido repetido nunca se cobra dos veces (consumidor idempotente) ([ADR 0008](docs/adr/0008-retries-dead-letters-idempotency.md)). Topología: [rabbitmq/](rabbitmq/README.md); evento: [OrderCreated](docs/events/order-created.md).

## Hoja de ruta

| # | Concepto | Estado | ADR | Publicación |
| --- | --- | --- | --- | --- |
| 0 | Flujo de entrega y salvaguardas del repositorio | ✅ | [0004](docs/adr/0004-delivery-workflow.md) | [#0](https://lnkd.in/p/dg9x8d_k) |
| 1 | Imágenes de contenedor ligeras, seguras y verificables | ✅ | [0005](docs/adr/0005-container-image-strategy.md) | [#1](https://lnkd.in/p/dGm8hzYh) |
| 2 | Colas vs. pub/sub | ✅ | [0006](docs/adr/0006-messaging-model.md) | [#2](https://lnkd.in/p/dpUt5nvm) |
| 2+ | Plataforma Spring Cloud (gateway, config, registry), base de datos por servicio, manifiestos Kubernetes | ✅ | [0007](docs/adr/0007-spring-cloud-platform.md) | — |
| 3 | Idempotencia, reintentos y DLQ | ✅ | [0008](docs/adr/0008-retries-dead-letters-idempotency.md) | — |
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
docker compose up --build -d                              # broker, bases de datos, Spring Cloud y los servicios
curl -X POST localhost:8080/api/orders -H "Content-Type: application/json" -d '{"customer":"ana","amount":99.9}'
docker compose logs payment-worker notification-worker    # el pedido se cobró y se notificó
docker compose up -d --scale payment-worker=2             # dos réplicas se reparten la cola de pagos
docker compose up -d --scale order-api=2                  # el gateway reparte las peticiones entre las dos
scripts/demo-messaging.sh                                 # colas vs. pub/sub, medido
scripts/demo-failures.sh                                  # reintentos, DLQ y duplicados, medido
```

Panel de RabbitMQ: <http://localhost:15672> (`lab` / `lab`, solo local). Panel de Eureka: <http://localhost:8761>. Cada servicio también se publica
en GitHub Container Registry con SBOM y procedencia ([docs/releasing.md](docs/releasing.md#container-image)).

En Kubernetes (kind), la misma plataforma con dos réplicas de `order-api`, comprobada de punta a punta:

```bash
scripts/kind-up.sh                # clúster, imágenes, manifiestos k8s/, pedidos de prueba por el gateway
kind delete cluster --name dsl    # elimina el clúster
```

Compilar y probar sin Docker (las pruebas de repositorio levantan PostgreSQL/MySQL con Testcontainers, así que necesitan Docker):

```bash
cd order-api          # o la carpeta de cualquier otro servicio
./mvnw verify          # compila, prueba, verifica el formato y genera la cobertura
./mvnw spotless:apply  # corrige el formato
```

## Estructura del repositorio

```
gateway/              punto de entrada único (Spring Cloud Gateway)
config-server/        configuración de todos los servicios (Spring Cloud Config)
discovery-server/     registro de servicios (Eureka)
order-api/            API HTTP: guarda pedidos (PostgreSQL) y publica OrderCreated
payment-worker/       consumidor: cobra los pedidos (simulado) y guarda los pagos (MySQL)
notification-worker/  consumidor: notifica a los clientes (simulado)
rabbitmq/             topología de mensajería (exchanges, colas, bindings, políticas de retry y dead-letter)
k6/                   pruebas de carga
k8s/                  manifiestos de Kubernetes (kustomize)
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
