# Quarkus 4, Jackson 3, and M80 0.6.1 Upgrade

## Status

Implemented on `fix/build-green-m80-v0.6.1`.

## Motivation

The project currently combines Quarkus `3.40.2` with Quarkus Helm `2.0.0`.
Quarkus Helm 2 targets Quarkus 4. The mismatched platform resolves an older
Dekorate API at build time, while the Helm extension calls its newer
`tools.jackson`-based API. GitHub Actions therefore fails during Helm chart
generation with `NoSuchMethodError` from `Serialization.unmarshal`.

Quarkus 4 also moves the supported JSON stack from Jackson 2
(`com.fasterxml.jackson`) to Jackson 3 (`tools.jackson`). The existing direct
Jackson 2 BOM override must be removed rather than upgraded independently.

M80 `v0.6.1` adds emulator correctness fixes for page tokens, version-pinned
network connector handling, image version readback, and model-limit checking.
It also supports the release-gate-safe CLI injection mechanism used by its UAT
runner.

## Scope

- Upgrade the Quarkus platform BOMs to `4.0.2.1`.
- Retain Quarkus Helm `2.0.0`, which aligns with Quarkus 4.
- Remove the Jackson 2 BOM override. Migrate direct core, databind, and test
  usage from `com.fasterxml.jackson` to `tools.jackson`; retain
  `com.fasterxml.jackson.annotation`, which Jackson 3 continues to use.
- Align explicit Fabric8 dependencies with Quarkus 4's `8.0.0` platform version.
- Pin the M80 source checkout and container image to `v0.6.1`.
- Replace the local rewrite of M80's Dockerfile with the upstream-supported
  `uat/microvm-linux-<arch>` build-context mechanism.
- Enable M80 endpoint tests where the emulator supplies VM endpoint TLS and
  DNS, while continuing to exclude tests that require guest code to perform
  internet egress.

## Compatibility and Migration Notes

The migration remains on Java 25, which exceeds Quarkus 4's Java 21 minimum.
Jackson 3 moves core and databind to `tools.jackson`, while annotations remain
in `com.fasterxml.jackson.annotation`; its built-in java.time support replaces
`JavaTimeModule`, and `JacksonException` replaces `JsonProcessingException`.
Kubernetes/Fabric8 and Quarkus-managed dependencies resolve from the Quarkus 4
BOM. Explicit Fabric8 management must therefore use `8.0.0`, avoiding a mixed
Fabric8 7/8 classpath.

M80 is external test infrastructure. Pinning both the Git checkout and image
prevents the harness source from drifting away from the emulator image used by
CI. M80 `v0.6.1`'s pinned Chant/tsx toolchain requires Node.js 22, so the
Makefile and release workflow enforce that runtime. Existing M80 checkouts are
not overwritten automatically; contributors must run `make m80-clean` before
switching versions.

## Validation

The change requires all of the following before it is merged:

1. Maven compile and full test verification.
2. GraalVM native builds for the operator, CLI, and auth agent.
3. A full M80/k3d UAT run using M80 `v0.6.1`, including endpoint-auth cases.
4. Green GitHub Actions checks on the pull request.

The change does not replace real-EKS UAT for AWS behavior that M80 does not
emulate, including guest-process networking and AWS service integration.
