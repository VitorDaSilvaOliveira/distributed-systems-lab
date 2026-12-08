# Changelog

## [0.6.0](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/compare/v0.5.1...v0.6.0) (2026-12-08)


### Features

* **payment-worker:** charge each order once (idempotent consumer) ([#66](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/issues/66)) ([bddf7e3](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/commit/bddf7e3518c9e6e9b082ed9f94b53ce9d6365cb1)), closes [#60](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/issues/60)
* retry failed messages after a delay and park the rest in a DLQ ([#64](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/issues/64)) ([a8761ee](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/commit/a8761eef845a5e2d13b5419db9c4c2982755fb1f)), closes [#58](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/issues/58) [#59](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/issues/59)


### Documentation

* **adr:** record the retry, dead-letter and idempotency strategy ([#68](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/issues/68)) ([38d176f](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/commit/38d176f4ff807e9e45bf8e30c67891a830855800)), closes [#62](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/issues/62)

## [0.5.1](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/compare/v0.5.0...v0.5.1) (2026-12-08)


### Build

* **deps:** Bump com.google.guava:guava ([a076016](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/commit/a0760167b1d1a7c8fedd9bfadeed80a16fc8f4b6))
* **deps:** Bump com.google.guava:guava from 33.7.2-jre to 33.8.0-jre in /discovery-server in the maven group across 1 directory ([#56](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/issues/56)) ([a076016](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/commit/a0760167b1d1a7c8fedd9bfadeed80a16fc8f4b6))
* **tools:** Bump aquasec/trivy ([997dad5](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/commit/997dad5ea67638f981bf3c2d7c971272d693f129))
* **tools:** Bump aquasec/trivy from 0.76.2 to 0.77.0 in /tools in the tools group across 1 directory ([#54](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/issues/54)) ([997dad5](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/commit/997dad5ea67638f981bf3c2d7c971272d693f129))

## [0.5.0](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/compare/v0.4.0...v0.5.0) (2026-12-08)


### Features

* Spring Cloud platform, database per service and Kubernetes manifests ([#55](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/issues/55)) ([ae6e314](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/commit/ae6e31402c30d83f8c493c185826546001bd51e8))


### Documentation

* link the post of step [#2](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/issues/2) ([#52](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/issues/52)) ([62530b8](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/commit/62530b8343acef3a17a10f5a677930cf093c3074)), closes [#44](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/issues/44)

## [0.4.0](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/compare/v0.3.0...v0.4.0) (2026-12-02)


### Features

* add payment and notification workers ([#47](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/issues/47)) ([b0275aa](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/commit/b0275aa63af47757da2306ff23c5d57a2397eaf2)), closes [#39](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/issues/39) [#40](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/issues/40) [#41](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/issues/41)
* **order-api:** publish OrderCreated to RabbitMQ ([#46](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/issues/46)) ([d429e63](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/commit/d429e63bffaf0e0021c263e61d091ccc11fa2a79)), closes [#37](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/issues/37) [#38](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/issues/38)


### Documentation

* **adr:** record the messaging model ([#49](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/issues/49)) ([fe6b17e](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/commit/fe6b17eeec3e556b520cf88191c74ac4bfd5e7ae)), closes [#43](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/issues/43)
* link the post of step [#1](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/issues/1) ([#36](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/issues/36)) ([756a84d](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/commit/756a84dff729774e0d064928223176f2bda1ce61)), closes [#18](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/issues/18)


### Continuous Integration

* cache image builds to avoid Maven Central rate limits ([#50](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/issues/50)) ([be98a09](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/commit/be98a09ae6dbc69afdf00ee6e185d0ba4191215e))

## [0.3.0](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/compare/v0.2.1...v0.3.0) (2026-11-30)


### Documentation

* add an index of architecture decision records ([#27](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/issues/27)) ([4ea1ff6](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/commit/4ea1ff6492e19055532653fec2ede03ae2792601))
* **adr:** record the container image strategy ([#35](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/issues/35)) ([6a8c173](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/commit/6a8c173a6756d5f108a56077d957ac1212572ae6)), closes [#11](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/issues/11) [#22](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/issues/22)


### Build

* make image measurements reproducible ([#30](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/issues/30)) ([caa40f5](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/commit/caa40f5e76aa08a5874961f0e2e3bd30e5a3dcc3))
* measure compressed and uncompressed image size ([#31](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/issues/31)) ([2eb882a](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/commit/2eb882a9fb608788ecd2409d8cb9b167f933c367))
* pin base images by digest ([#28](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/issues/28)) ([8e415a4](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/commit/8e415a4e51e53845f972f73e83526a7ec34336b0))
* speed up the cold build of the image ([#32](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/issues/32)) ([15190d7](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/commit/15190d77fb2cca986b5752f33d2b52dcd5e10a82))


### Continuous Integration

* publish the image to GHCR with SBOM and provenance ([#34](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/issues/34)) ([58bbb98](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/commit/58bbb986741f64aeab01d296b51a47953b809110)), closes [#15](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/issues/15)
* scan the image for vulnerabilities with Trivy ([#33](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/issues/33)) ([132c048](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/commit/132c0487a67c65ee484b62e0a169e0977169aab0))

## [0.2.1](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/compare/v0.2.0...v0.2.1) (2026-11-25)


### Documentation

* translate the README into Portuguese and Spanish ([#25](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/issues/25)) ([e053c02](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/commit/e053c02e9d526f41e4b3a6bb8a5ab90da8f1b79a))

## [0.2.0](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/compare/v0.1.1...v0.2.0) (2026-11-25)


### Documentation

* record the delivery workflow (ADR 0004) ([#23](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/issues/23)) ([72a41b6](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/commit/72a41b679c72c22aa18b1f8e414b1c7b1398f247))

## [0.1.1](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/compare/v0.1.0...v0.1.1) (2026-11-25)


### Build

* upgrade to Java 25, Spring Boot 4.2 and Maven 3.10 ([#9](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/issues/9)) ([24a8eeb](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/commit/24a8eeb9f9f822a3d26ca833b9673f500274d3c3))


### Continuous Integration

* automate releases with release-please ([#19](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/issues/19)) ([863cdba](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/commit/863cdbaae3c16d41965005e5b3fd14bd14e84479))
* **deps:** Bump actions/setup-java from 5 to 6 ([#6](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/issues/6)) ([c6e11b8](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/commit/c6e11b8bcadc65115ad44c0c6278b3e5891a4d67))
* **deps:** Bump actions/upload-artifact from 4 to 7 ([#3](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/issues/3)) ([c2b189e](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/commit/c2b189e5f2567ba7d62228d9110ae701c7360161))
* harden workflows and tune Dependabot ([#10](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/issues/10)) ([60133a2](https://github.com/VitorDaSilvaOliveira/distributed-systems-lab/commit/60133a29682bf8d4607154c425c25c9d6c3bc5b8))
