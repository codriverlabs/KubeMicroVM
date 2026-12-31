# Container Image Namespace Migration

## Motivation

Container images must be published under the `plasticity-of-cloud` organization and
separated by edition. The current `codriverlabs` image paths are inconsistent between
local build scripts, deployment scripts, generated Helm values, and release workflows.

## Target layout

Community images remain in the `codriverlabs` organization:

```text
ghcr.io/codriverlabs/kubemicrovm/<image>:<tag>
<account>.dkr.ecr.<region>.amazonaws.com/codriverlabs/kubemicrovm/<image>:<tag>
```

PRO images are published by `plasticity-of-cloud`:

```text
ghcr.io/plasticity-of-cloud/kubemicrovm-pro/<image>:<tag>
<account>.dkr.ecr.<region>.amazonaws.com/plasticity-of-cloud/kubemicrovm-pro/<image>:<tag>
```

Community image names are `kube-microvm-operator` and `microvm-auth-agent`.
PRO image names are `kube-microvm-operator` and `microvm-gateway`.

Helm charts remain OCI artifacts in their existing chart namespaces unless a separate
chart-registry migration is approved.

## Implementation

1. Update Community Quarkus configuration, build scripts, installer defaults, and
   release workflow image references to use `kubemicrovm`.
2. Update PRO Quarkus configuration, local build/deployment scripts, and release
   workflow image references to use `kubemicrovm-pro`.
3. Remove hard-coded `codriverlabs` image paths from active configuration and current
   user-facing documentation. Preserve historical UAT reports as records.
4. Preserve the existing Community `codriverlabs` workflow identity and package token;
   publishing remains within that organization.

## Testing

- Run each repository's Maven build and tests.
- Verify generated Helm manifests contain the intended operator and sidecar image paths.
- Verify local build commands pass the intended Quarkus registry, group, name, and tag.
- Before release, publish tagged RC images to GHCR and private ECR, then run EKS UAT.
