# CI/CD roadmap (M4 · CI/CD platform, M5 · Continuous delivery)

Status: planned, 2026-12-08. Work is tracked in GitHub issues; this page explains the *why* and the
order. Each issue carries its own evidence, acceptance criteria and rejected alternatives.

## Where we are (measured, not assumed)

| Finding | Evidence | Issue |
|---|---|---|
| `main` is **not protected**, although `ci.yml` and ADR-0010 say every job is a required check | `GET branches/main/protection` → 404; `GET rulesets` → `[]` | #33 |
| Secret scanning, push protection and Dependabot security updates are **off** on a public repo | `security_and_analysis` all `disabled` | #34 |
| PR time-to-verdict is set entirely by iOS: **22m35s**, of which `iosSimulatorArm64Test` is 18m31s; Linux jobs take < 1 min each | run 47526902587 step timings | #39 |
| `release.yml` has **never run**: no tags, no releases | `GET tags` / `GET releases` empty | #49 |
| iOS ships as **0.1.0 (1) for every tag**; Android `versionCode` is a per-workflow run number | `iosApp/project.yml`, `androidApp/build.gradle.kts` | #50 |
| The app is **never launched** in CI, and the minified release build is built but never run | no `androidDeviceTest` source sets; iOS job is `xcodebuild build` only | #46 #47 |
| Module boundaries (ADR-0003) are a KDoc comment plus an unchecked PR checkbox | `KmpFeatureConventionPlugin.kt`, PR template | #43 |
| Setup steps are copy-pasted in 8 jobs; workflows are never linted | `ci.yml`, `release.yml` | #35 |
| A CodeQL default setup would silently skip Kotlin (`build-mode: none` is Java-only) | GitHub docs: "Kotlin detected in no build" | #37 |
| Merge queue is unavailable (organization-owned repos only) | GitHub docs | #33 (mitigation) |

## Principles

1. **One required check (`ci-gate`).** Renaming or skipping jobs never blocks merges or lets red through.
2. **Fast PRs, wide nights.** PR verdict in ≤ 12 min; device matrices, benchmarks and release dry-runs run nightly, and a failure opens an issue.
3. **No silent false-green.** Every new gate must be shown failing once. This repo has already met that failure mode with detekt and KMP (ADR-0010), and CodeQL with Kotlin would be another case.
4. **Least privilege.** Read-only token by default; write, `id-token` and secrets only in the job that needs them, behind GitHub Environments with reviewers for store promotion; no `pull_request_target` with untrusted checkout.
5. **Forks stay green.** Every secret-dependent step degrades to an unsigned or skipped path with a notice.
6. **Measure before optimising.** The iOS speed-up, dependency verification and Gradle Play Publisher compatibility are spikes that end in an ADR.

## Order of work

```mermaid
flowchart LR
  subgraph W0[Wave 0 · guard main]
    A1[#33 ruleset + ci-gate] --> A3[#35 actionlint/zizmor + composite]
    A2[#34 security features]
    A6[#38 conventional titles]
  end
  subgraph W1[Wave 1 · fast, clear signal]
    B1[#39 iOS ≤12 min] --> B2[#40 path-aware CI]
    B3[#41 test reports + flakes]
    B5[#43 module boundaries]
    B4[#42 coverage delta]
    A4[#36 dep verification spike]
  end
  subgraph W2[Wave 2 · run the app]
    D1[#46 Android emulator, minified]
    D2[#47 iOS XCUITest]
    B7[#45 nightly]
    B6[#44 size + dep guard]
    A5[#37 CodeQL + Scorecard]
    D3[#48 process death]
  end
  subgraph W3[Wave 3 · deliver]
    C1[#49 release dry-run] --> C2[#50 release-please + versions]
    C2 --> C3[#51 provenance + SBOM]
    C2 --> C5[#53 Play lane] & C6[#54 App Store lane]
    C5 & C6 --> C4[#52 internal CD]
    C7[#55 desktop signing]
    C5 --> C8[#56 runbook]
  end
  A1 --> B2
  A6 --> C2
  D1 & D2 --> B7
  W0 --> W1 --> W2 --> W3
```

Epics: #29 governance & supply chain · #30 CI signal · #31 device-level verification · #32 continuous delivery.
Existing issues folded in: #3 (release; superseded by #32), #22, #24, #25, #26, #28.

## Target SLOs once M4 is complete

| Metric | Target |
|---|---|
| PR p50 time-to-verdict | ≤ 12 min (docs-only < 2 min) |
| `main` commits green | ≥ 95% |
| Known flaky tests on `main` (14 days) | 0 |
| Merges to `main` without a green `ci-gate` | impossible |
| Release artifacts with verifiable provenance | 100% |
