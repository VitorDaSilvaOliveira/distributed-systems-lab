# Architecture decision records

Every significant decision of the lab is recorded here, numbered in order and never edited after
acceptance: a new ADR supersedes an old one ([ADR 0001](0001-record-architecture-decisions.md)).
New ADRs start from the [template](0000-template.md).

| ADR | Decision | Status | Step |
| --- | --- | --- | --- |
| [0001](0001-record-architecture-decisions.md) | Record architecture decisions | Accepted | — |
| [0002](0002-java-and-spring-boot.md) | Java 21 and Spring Boot 3.5 for services | Superseded by [0003](0003-java-25-and-spring-boot-4.md) | — |
| [0003](0003-java-25-and-spring-boot-4.md) | Java 25 and Spring Boot 4 for services | Accepted | — |
| [0004](0004-delivery-workflow.md) | Delivery workflow and repository guardrails | Accepted | #0 |
| [0005](0005-container-image-strategy.md) | Container image strategy: multi-stage, distroless, pinned, scanned and attested | Accepted | #1 |
| [0006](0006-messaging-model.md) | Messaging: pub/sub between services, a queue inside each service (RabbitMQ) | Accepted | #2 |
| [0007](0007-spring-cloud-platform.md) | Spring Cloud platform (gateway, config server, registry) and a database per service | Accepted | #2+ |
| [0008](0008-retries-dead-letters-idempotency.md) | Failures and duplicates: broker retry queues, dead-letter queues, idempotent consumers | Accepted | #3 |
