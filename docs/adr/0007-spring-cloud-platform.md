# 0007. Spring Cloud platform (gateway, config server, registry) and a database per service

- **Status:** Accepted
- **Date:** 2026-12-08

## Context

Up to step #2 the platform was three services and a broker. Clients called `order-api` directly on its
own port. Each service carried its broker address and credentials in its own `application.yml`. Orders
lived only in memory: a restart lost them, and `payment-worker` kept no record of what it had charged.

That shape stops working as soon as there is more than one instance or more than one HTTP service:

- clients would need to know every service and every instance, and change whenever one moves or scales;
- the same settings (broker, registry, actuator) would be copied into every service and drift apart;
- without a store of their own, services cannot be restarted, scaled or reasoned about.

The lab should also run the way it would in production: on Kubernetes, not only on docker compose.

## Options considered

1. **Keep direct calls and per-service configuration** — nothing new to run, but every new service or
   replica leaks into the clients, and configuration changes touch every repository folder.
2. **Spring Cloud: Gateway, Config Server and Eureka** (chosen) — one entry point routes by path and
   load-balances over the instances in the registry (`lb://order-api`); every service fetches its
   settings from the config server at startup; services register themselves and the gateway follows
   instances as they come and go. Same API on docker compose, Kubernetes or VMs.
3. **Kubernetes-native only: Ingress/Gateway API, ConfigMaps, Service DNS** — fewer moving parts on a
   cluster (the platform already provides discovery and configuration), but nothing equivalent outside
   Kubernetes, so docker compose and the cluster would behave differently.
4. **One shared database** — simpler joins and one backup, but every service would depend on the others'
   schema, and one migration could break them all.

## Decision

Add three Spring Cloud services: `gateway` (Spring Cloud Gateway, the only public entry point:
`/api/orders/**` goes to `order-api`), `config-server` (native profile, the configuration lives in this
repository under `config-server/src/main/resources/config/`) and `discovery-server` (Eureka). Every
other service imports its configuration from the config server and fails fast without it. Clients
resolve `${...}` placeholders against their own environment. So docker compose and the Kubernetes
manifests only set variables, and secrets never pass through the config server.

Give each service its own database, chosen for that service: `order-api` on PostgreSQL, `payment-worker`
on MySQL. Flyway owns each schema; Hibernate only validates it. Repository tests run against the real
engine with Testcontainers, not an in-memory substitute.

Ship Kubernetes manifests (`k8s/`, kustomize) for the whole platform and a script that runs it on kind
end to end (`scripts/kind-up.sh`).

## Consequences

- Clients know one address. Scaling `order-api` needs no client change: new instances register and the
  gateway spreads requests over them (checked on compose with `--scale order-api=2`, and on kind with two
  replicas by `scripts/kind-up.sh`: 10 orders, 5 on each pod).
- Shared settings (broker, registry, actuator) are written once. A service's own file wins on conflicts.
- Three more processes to run, build, scan and keep updated (added to CI, image publishing, Dependabot
  and releases). The config server and the registry are now on the startup path: services fail fast and
  are restarted until they are up (compose `restart: on-failure`; on Kubernetes, the script applies
  tiers in order to avoid restart back-off).
- On Kubernetes, Eureka duplicates what the cluster already does (Service DNS and endpoints). It is kept
  so the platform behaves the same everywhere; dropping it on the cluster (Spring Cloud Kubernetes
  discovery, or the gateway pointing at Service DNS) is a contained change in the gateway's routes.
- Database per service means no cross-service joins or transactions. `order-api` still writes to
  PostgreSQL and publishes to RabbitMQ as two separate steps, and a broker outage loses the event: that
  gap is step #4 (outbox). `payment-worker` stores payments but does not deduplicate redeliveries yet:
  step #3 (idempotency).
- Credentials in `k8s/` and `docker-compose.yml` are lab values. A real cluster takes them from a secret
  store. Image versions in `k8s/` are pinned like in `docker-compose.yml` and updated together with it.
- Production concerns on Kubernetes (autoscaling, disruption budgets, network policies, ingress, TLS)
  remain step #8.
