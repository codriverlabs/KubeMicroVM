# KubeMicroVM — Robot Framework UAT

Automated User Acceptance Tests that validate every step in the user guides works
exactly as documented.

## Running Locally with m80 (No AWS Required)

The fastest way to run the UAT suite is against
[m80](https://github.com/INTENTIUS/m80), an open-source AWS Lambda MicroVMs API
emulator. No AWS account, no credentials, ~5 minutes end-to-end.

```bash
# Prerequisites: docker, k3d (https://k3d.io), kubectl, helm, Node.js 22, npm
make full                     # clone m80, spin up k3d, run all suites, tear down
make m80-up && make m80-run   # step by step — leaves the cluster running
make m80-down                 # tear down when done
```

Results land in `uat/results/m80/report.html`.

**Pass matrix**: the 2026-12-28 M80 `v0.6.1` run passed **72 tests**, with
one EKS-only Pod Identity test skipped. See
[the M80 testing design](../docs/design/m80-local-testing.md) for the current
coverage and emulator limits.

## Release Candidate Workflow

UAT runs against **release candidate (rc) versions** built and published by GitHub
Actions. The workflow is:

1. Push a tag: `git tag v1.0.17 && git push origin v1.0.17`
2. GitHub Actions builds native binaries, container images, and Helm chart → publishes
   to `ghcr.io/codriverlabs/helm/kube-microvm-operator`
3. Update `CHART_VERSION` in `resources/variables.robot` to match the tag (without `v` prefix)
4. Run UAT — the suite auto-installs the operator from GHCR if not already deployed

Each release is immutable in GitHub Packages. RC builds follow the pattern
`v<version>-rc<n>` (e.g. `v1.0.17-rc3`); promote to GA by tagging without
the `-rc` suffix once all UAT suites pass.

**Results are stored per-version** in `results/v<version>/` for comparison across runs.

## Prerequisites

```bash
pip install robotframework
```

The cluster must have:
- Pod Identity association for the operator SA
- `microvm` CLI in PATH
- AWS credentials with access to Lambda MicroVMs API

> **Operator installation is automatic.** If the operator is not found on the cluster,
> the UAT suite setup installs it from GHCR using the `CHART_VERSION` in
> `resources/variables.robot`. To force a fresh install, uninstall first:
> `helm uninstall kube-microvm-operator -n kube-microvm`

> **VPC endpoints are not required.** The UAT suites work against any EKS cluster
> with outbound internet access to the Lambda MicroVMs API. VPC endpoints are only
> needed for clusters in private subnets with no internet egress — that is a
> deployment configuration, not a UAT prerequisite.

## Recommended run order

The suites are independent (each creates and cleans up its own resources), but
running **Quick Start first** (`01_quick_start.robot`) is recommended because:

1. It validates the complete operator install — operator running, webhooks active,
   namespace labelled, image build works end-to-end
2. It exercises the baseline that all other guides assume (working operator + image)
3. If `01_quick_start.robot` fails, the remaining suites will likely also fail

```bash
cd uat

# Default run — all functional suites (excludes performance)
robot --outputdir results --exclude performance tests/

# Include performance test (~15-20 min, depends on account limits)
robot --outputdir results -i performance tests/

# Run everything including performance
robot --outputdir results tests/

# On an emulated control plane (m80/k3d) — skip EKS-only checks (Pod Identity)
# and the tests that need code inside the VM to reach the internet. Add
# --exclude m80-endpoint-auth when m80 does not serve VM endpoints
# (M80_VM_ENDPOINTS unset) — see docs/design/m80-local-testing.md
robot --outputdir results --exclude performance --exclude m80-guest-egress \
  --variable EMULATED:true tests/
```

## Quick Start (single command)

```bash
cd uat

# Step 1 — validate cluster setup (hard stop if IAM/Pod Identity/CRDs not ready)
robot --outputdir results tests/00_cluster_setup.robot

# Step 2 — run all functional suites
robot --outputdir results --exclude performance tests/
```

If step 1 fails, fix the issue (the error message tells you exactly what to run)
before proceeding to step 2. Running step 2 on a misconfigured cluster produces
60+ cryptic failures that are hard to diagnose.

**One-liner** (skips hard stop — not recommended for CI):

```bash
robot --outputdir results --exclude performance tests/
```

## Structure

```
uat/
├── resources/
│   ├── variables.robot          # Account, region, bucket, versions
│   ├── common.resource          # Shared keywords (kubectl, wait, token, curl)
│   └── cluster_setup.resource   # Prerequisite verification + auto-setup
├── tests/
│   ├── __init__.robot           # Directory-level setup (installs operator if missing)
│   ├── 00_cluster_setup.robot   # Standalone cluster validation (run first)
│   ├── 01_quick_start.robot     # Quick Start guide (9 tests)
│   ├── 02_rbac.robot            # RBAC guide (8 tests)
│   ├── 03_networking.robot      # Networking guide (5 tests)
│   ├── 04_pod_token_injection.robot  # Pod Token Injection (9 tests)
│   ├── 05_replicaset.robot      # ReplicaSet guide (5 tests)
│   ├── 06_microvm_class.robot   # MicroVMClass guide (6 tests)
│   ├── 07_drift_autosuspend.robot    # Drift & Auto-Suspend (5 tests)
│   ├── 08_memory_sizing.robot   # Memory Sizing guide (6 tests)
│   ├── 09_performance_scale.robot    # Performance: 1000 VMs via ReplicaSet (8 tests)
│   ├── 10_burst_quota_warmup.robot   # Burst: 3×500 parallel for quota warmup (8 tests)
│   ├── 11_admission_and_failed_state.robot # Admission and failed-state validation
│   ├── 12_cpu_architecture.robot     # CPU Architecture guide (4 tests)
│   └── 99_final_cleanup.robot        # Removes remaining shared resources
├── templates/
│   ├── burst/                   # Burst test templates (image + replicaset)
│   └── ...
├── fixtures/
│   ├── microvm-hello-node/      # Simple HTTP server
│   ├── microvm-net-test/        # Outbound connectivity tester
│   └── microvm-burst-worker/    # Stateless compute worker
├── run-burst-warmup.sh          # Loop runner for sustained quota warmup
└── results/                     # Generated reports (gitignored)
```

## Dependency Chain

Each suite depends on cluster infrastructure being ready:

```
__init__.robot (Setup Cluster If Needed)
    └── 00_cluster_setup.robot (validate prerequisites)
    └── 01_quick_start.robot   (recommended baseline — run first)
    └── 02_rbac.robot          (independent — creates own resources)
    └── ...
```

- `__init__.robot` runs `Setup Cluster If Needed` once when you run the full `tests/` directory
- Each individual suite also calls `Verify Cluster Ready` to fail fast with a clear message
- Suites are independent — each creates and cleans up its own test resources
- `01_quick_start.robot` is the recommended first suite as it validates the complete baseline

## Customization

Override variables for a different cluster:

```bash
robot --variable REGION:eu-west-1 \
      --variable ACCOUNT_ID:<ACCOUNT_ID> \
      --variable CHART_VERSION:1.0.2 \
      --variable CODEBASE_PATH:/path/to/KubeMicroVM \
      --outputdir results tests/
```

## Tags

| Tag | Meaning |
|-----|---------|
| `smoke` | Minimal subset — 1 key test per guide |
| `setup` | Cluster prerequisite checks |
| `critical` | Must-pass for any testing to proceed |
| `destructive` | Terminates VMs externally or scales down |
| `performance` | 1000-VM single ReplicaSet scale test |
| `burst` | 3×500 parallel burst for quota warmup |
| `quick-start`, `rbac`, `networking`, etc. | Per-guide tags |

## Burst Quota Warmup

The burst test generates sustained high-throughput `RunMicrovm` API calls to trigger
AWS's automatic quota increase mechanism (as advised by support ticket).

### Single run

```bash
robot --outputdir results/burst -i burst tests/10_burst_quota_warmup.robot
```

### Sustained loop (recommended for quota warmup)

```bash
# 6 waves, 35 minutes apart (~3.5 hours total)
./uat/run-burst-warmup.sh

# Custom: 10 waves, 30 minutes apart (~5 hours)
./uat/run-burst-warmup.sh --waves 10 --interval 30
```

Each wave creates 3 ReplicaSets × 500 replicas = 1500 `RunMicrovm` API calls,
observes throughput for ~10 minutes, then drains all VMs before the next wave.

Results are stored in `results/burst-warmup/<timestamp>/` with:
- `progress.log` — human-readable timeline
- `summary.csv` — per-wave metrics for trend analysis
- `wave-N/` — full Robot Framework reports per wave

### What to attach to the support ticket

1. `progress.log` — shows sustained demand over time
2. `summary.csv` — shows whether throughput improved across waves
3. Screenshot of the performance summary from any wave's `log.html`
