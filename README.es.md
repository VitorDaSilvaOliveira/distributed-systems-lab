<!-- translation-of: README.md sha:5aeb6103e8f115a9bb87d31b97b6d213c4953d36 (update with: scripts/translations.sh sync) -->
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
    api -. "#2" .-> broker[(Message broker)]
    broker -.-> pay[payment-worker]
    broker -.-> notif[notification-worker]
```

Las partes punteadas llegan en los próximos pasos.

## Hoja de ruta

| # | Concepto | Estado | ADR | Publicación |
| --- | --- | --- | --- | --- |
| 0 | Flujo de entrega y salvaguardas del repositorio | ✅ | [0004](docs/adr/0004-delivery-workflow.md) | [#0](https://lnkd.in/p/dg9x8d_k) |
| 1 | Imágenes de contenedor ligeras, seguras y verificables | ✅ | [0005](docs/adr/0005-container-image-strategy.md) | [#1](https://lnkd.in/p/dGm8hzYh) |
| 2 | Colas vs. pub/sub | ⏳ | — | — |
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
docker compose up --build -d
curl -X POST localhost:8080/orders -H "Content-Type: application/json" -d '{"customer":"ana","amount":99.9}'
curl localhost:8080/orders
```

O ejecuta la imagen publicada (con SBOM y procedencia, ver [docs/releasing.md](docs/releasing.md#container-image)):

```bash
docker run --rm -p 8080:8080 ghcr.io/vitordasilvaoliveira/distributed-systems-lab/order-api:latest
```

Compilar y probar sin Docker:

```bash
cd order-api
./mvnw verify          # compila, prueba, verifica el formato y genera la cobertura
./mvnw spotless:apply  # corrige el formato
```

## Estructura del repositorio

```
order-api/        servicio Spring Boot
k6/               pruebas de carga
scripts/          herramientas del repositorio
docs/adr/         registros de decisión de arquitectura
.github/          workflows de CI, plantillas, Dependabot
```

## Cómo contribuir

Consulta [CONTRIBUTING.md](CONTRIBUTING.md) (en inglés). Los commits siguen [Conventional Commits](https://www.conventionalcommits.org/).

## Licencia

[MIT](LICENSE)
