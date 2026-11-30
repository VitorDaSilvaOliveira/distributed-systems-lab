# 0005. Container image strategy

- **Status:** Accepted
- **Date:** 2026-11-30

## Context

Every service of the lab ships as a container image, and from step #2 on there will be more than one
(`order-api`, `payment-worker`, `notification-worker`). The way the first image is built becomes the
template for the others, so it has to be decided on purpose.

The first image was the usual first attempt ([`Dockerfile.naive`](../../order-api/Dockerfile.naive)):
one stage on the full Maven + JDK image, `COPY . .`, build and run in the same image. Measured on a
GitHub-hosted runner ([results](../results/01-container-images.md)), it:

- weighs **294 MB compressed** (what every pull downloads) and 691 MB on disk;
- ships the build tooling to production: Maven, a JDK, the sources and the local Maven repository;
- has **320 known vulnerabilities, 172 of them with a fix available**, the high ones in Maven's own jars;
- runs as **root**, with a shell;
- takes **19 s to rebuild after a one-line change**, because `COPY . .` invalidates every layer and
  downloads every dependency again;
- depends on a mutable tag (`maven:3.10-...`): the same Dockerfile can produce a different image tomorrow.

An image is also something other people run. Nothing in the naive setup says what is inside it or
which code built it.

## Options considered

The naive image and the chosen one were built and measured with
[`scripts/measure-images.sh`](../../scripts/measure-images.sh); the other options were evaluated, not built.

1. **Naive single stage** (baseline): simplest Dockerfile; everything above.
2. **Multi-stage + Spring Boot layered jar + distroless Java runtime** (chosen): a build stage on the
   official Maven image and a runtime stage on `gcr.io/distroless/java25-debian13:nonroot`, with only a
   JRE, the application layers and no shell or package manager. **95 MB compressed (−68 %), 19 → 6 s
   rebuild, 0 vulnerabilities with a fix available, non-root.** Cannot be debugged with `docker exec sh`.
3. **Alpine JRE** (`eclipse-temurin:25-jre-alpine`): small and familiar, but it keeps a shell and a
   package manager in production, and musl libc differs from the glibc the JDK is mostly tested on.
   Smaller than distroless in megabytes, not in what an attacker can use.
4. **Custom JRE with `jlink`**: the smallest Java runtime (only the modules the application uses),
   but the module list has to be maintained by hand (`jdeps` misses what Spring loads by reflection),
   and the image still needs a base OS layer and its own patching.
5. **Cloud Native Buildpacks** (`./mvnw spring-boot:build-image`): no Dockerfile, layered images and an
   SBOM out of the box. Less control over the base image and the build, a large builder image to pull,
   and it hides the very mechanics this step is meant to show.
6. **GraalVM native image**: startup in milliseconds and a fraction of the memory, but builds that take
   minutes and gigabytes of RAM, reflection metadata to maintain, and a runtime different from the JVM
   the tests run on. Worth it for scale-to-zero or CLI-like workloads, not for this service today.

## Decision

Service images are built with a **multi-stage Dockerfile**: the Spring Boot layered jar is extracted in
a build stage on the official Maven image and copied onto a **distroless Java runtime, running as a
non-root user**. Every image is:

- **pinned**: base images by digest, updated by Dependabot pull requests;
- **gated**: CI fails on HIGH or CRITICAL vulnerabilities with a fix available (Trivy) and reports all of
  them to code scanning, on every pull request, on `main` and weekly;
- **verifiable**: published to GitHub Container Registry with an SPDX SBOM, SLSA provenance and a signed
  GitHub build provenance attestation ([docs/releasing.md](../releasing.md#container-image)).

## Consequences

- Images are about three times smaller to pull and store, and a code change rebuilds in seconds.
- Fixable vulnerabilities cannot reach `main`; unfixable ones are visible and close themselves when a
  newer base digest ships the fix. Today 8 HIGH findings in Debian's `libexpat1` and `libuuid1` have
  no fix released.
- Anyone can check what an image contains and which repository, workflow and commit built it.
- **No shell in production**: debugging uses an ephemeral debug container (`docker debug`,
  `kubectl debug`) or logs, metrics and traces (step #6), not `docker exec sh`.
- The Maven version of the build image and of the Maven Wrapper must match (the build fails if they
  drift), and the `maven` image is updated by hand together with the wrapper.
- The JVM sizes its heap with `-XX:MaxRAMPercentage=75`, which only makes sense with a container memory
  limit; limits and requests are set in step #8 (Kubernetes).
- Cold builds are as fast as the naive image (26 s on the runner) only because the build stage avoids
  slow steps; the first optimized version was 50 % slower. Build time is measured, not assumed.
- Image signing with cosign and a size/vulnerability report on each pull request are not done yet.
