# KMP Commerce

[![CI](https://github.com/devzahirul/kmp-commerce/actions/workflows/ci.yml/badge.svg)](https://github.com/devzahirul/kmp-commerce/actions/workflows/ci.yml)

A production-grade **Kotlin Multiplatform** e-commerce app for **Android, iOS and Desktop**. The UI
is shared with Compose Multiplatform. It is built test-first, ships through GitHub Actions, and
runs against a realistic in-process mock backend until the real API exists.

> Every significant decision is written down with its **why, the alternatives, and what goes
> wrong without it**: see [`docs/adr/`](docs/adr).

## Features

| Area | What it does | Issue |
|---|---|---|
| Catalog | Search (debounced, latest-wins), category filter, sort, infinite paging, pull-to-refresh, offline first page | #11 #12 |
| Product detail | Gallery image, rating, stock state, add to cart with stock limits | #13 |
| Cart | Persistent (SQLite), quantity stepper clamped to stock, live price breakdown, free-shipping progress | #14 |
| Auth | Sign in / register, field validation, server-side field errors, demo account | #16 |
| Checkout | Address validation, shipping method, payment method, promo codes, **idempotent** order placement | #17 |
| Orders | Confirmation, order history, order detail, sign out | #18 |
| Platform | Android, iOS (SwiftUI host), Desktop (JVM); edge-to-edge, accessibility semantics | #7 #9 #10 |

Demo account: `demo@kmp.shop` / `Password123`. Promo codes: `SAVE10`, `WELCOME20`, `FLAT5`.

## Architecture

```mermaid
flowchart TB
  subgraph Apps
    A[androidApp] --> S
    I[iosApp · SwiftUI] --> S
    D[Desktop main] --> S
  end
  S[shared<br/>Koin graph · App shell · Nav3] --> F
  subgraph F[feature:*]
    direction LR
    auth & catalog & cart & checkout & orders
  end
  F --> DOM[core:domain<br/>use cases · repo interfaces · pricing]
  F --> DS[core:designsystem] & NAV[core:navigation]
  S --> DATA[core:data<br/>repository impls]
  DATA --> DOM
  DATA --> NET[core:network<br/>Ktor · DTOs · typed errors] & DB[core:database<br/>SQLDelight]
  NET -. engine .-> MOCK[core:mockbackend<br/>Ktor MockEngine]
  DOM --> M[core:model · core:common]
```

* **Unidirectional data flow.** Each screen has one `StateFlow<UiState>` and one `onAction(Action)`
  ([ADR-0004](docs/adr/0004-architecture-udf.md)).
* **Feature boundaries.** Features depend on domain interfaces only, so a screen cannot touch
  the database or HTTP ([ADR-0003](docs/adr/0003-modularization.md)). The build enforces this
  (`./gradlew verifyModuleGraph`). The real graph is generated in
  [`docs/architecture/module-graph.md`](docs/architecture/module-graph.md).
* **Typed errors.** Failures are `AppResult`/`AppError` values, not exceptions.
* **Money.** Amounts are `Long` minor units, and one `PriceCalculator` is shared by the client and
  the server ([ADR-0011](docs/adr/0011-money-and-pricing.md)).
* **Mock backend.** It is a real HTTP contract served by a Ktor `MockEngine`. It simulates latency,
  failures, auth, stock conflicts and idempotency keys
  ([ADR-0007](docs/adr/0007-networking-and-mock-backend.md)). Going to production means binding
  the real engine and base URL; nothing above the network layer changes.

## Tech stack

The stack is current as of 2026-12-04; see [ADR-0002](docs/adr/0002-toolchain-and-targets.md) for
why each version was chosen.

* Kotlin 2.5 · Compose Multiplatform 1.13 · AGP 9.5 (KMP Android library plugin) · Gradle 9.9
* Ktor 3.6 · kotlinx.serialization · kotlinx.coroutines 1.11 · kotlinx.datetime
* Koin 4.2 · SQLDelight 2.4 · Navigation 3 · lifecycle-viewmodel (multiplatform) · Coil 3
* Testing: kotlin.test, coroutines-test, Turbine, Compose UI test v2, hand-written fakes
* Quality: ktlint, detekt 2, Kover, Android Lint, warnings-as-errors

## Testing (TDD)

| Layer | Where | Runs on |
|---|---|---|
| Domain (pricing, validation, use cases) | `core/domain` commonTest | JVM, Android host, iOS sim |
| Network + mock server contract | `core/network`, `core/mockbackend` | JVM, Android host, iOS sim |
| Repositories against real in-memory SQLite | `core/data` | JVM, Android host, iOS sim |
| ViewModels (Turbine, virtual time) | `feature/*` commonTest | JVM, Android host, iOS sim |
| Compose UI tests per screen | `feature/*` desktopTest | JVM (no emulator) |
| DI graph and **end-to-end purchase journey** | `shared` desktopTest | JVM |

There are **173 tests** on the JVM target. The shared `commonTest` suite also runs on Android host
and on the iOS simulator. Line coverage is about **95%**, and CI fails below **85%**.

```bash
./gradlew desktopTest testAndroidHostTest     # all JVM + Android host tests
./gradlew iosSimulatorArm64Test               # on macOS
./gradlew ktlintCheck detekt koverVerify      # quality gates
./gradlew koverHtmlReport                     # build/reports/kover/html/index.html
```

## Running

| Platform | Command |
|---|---|
| Android | `./gradlew :androidApp:installDebug` (or run `androidApp` from Android Studio) |
| Desktop | `./gradlew :shared:run` |
| iOS | `brew install xcodegen && xcodegen generate --spec iosApp/project.yml --project iosApp && open iosApp/iosApp.xcodeproj` |

Requirements: JDK 21, and the Android SDK with platform 37 (minor API level 2). iOS needs Xcode on
macOS. The Xcode project is generated with XcodeGen and is not committed, so it never causes merge
conflicts.

## CI/CD

* **`ci.yml`** runs on every PR and every push to `main`, as four parallel jobs, followed by
  `ci-gate`, the single status check `main` requires, which passes only if all four did. On PRs,
  jobs that the diff cannot affect are skipped (docs-only PRs run none):
  * static analysis;
  * JVM tests plus the coverage gate (a summary appears on the job page);
  * an Android lint, debug and **minified release** build;
  * on macOS: iOS native tests, the framework link and an Xcode build.
* **`release.yml`** runs when you push a tag `vX.Y.Z` (or `vX.Y.Z-rc.N`) on a commit that is on
  `main`, or when you run **Tag release** (`tag-release.yml`) from the Actions tab on `main` with a
  version, which creates the tag on `main`'s tip and starts the release for you. Through `release-build.yml`, which CI also dry-runs whenever release inputs change, it
  re-verifies and then builds:
  * an Android APK/AAB, signed when the signing secrets are configured;
  * desktop installers (deb, dmg, msi);
  * an iOS simulator app.

  It then creates a **draft** GitHub Release for you to review and publish. Re-running it updates the draft.
* **Hardening.**
  * Actions are pinned to commit SHAs. Workflows are linted (actionlint) and security-audited
    (zizmor) on every PR. Checkouts never persist the token, and release builds use no caches.
  * The workflow token is read-only; only the publish job can write.
  * Dependabot keeps Gradle dependencies and Actions up to date.
  * The Gradle wrapper is validated.

Android release signing secrets: `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`,
`ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`.

## Project layout

```
androidApp/   iosApp/   shared/   build-logic/ (convention plugins)
core/{model,common,domain,network,mockbackend,database,data,designsystem,navigation,testing}
feature/{auth,catalog,cart,checkout,orders}
docs/adr/     .github/workflows/
```

## Roadmap

Planned work is tracked in [GitHub issues](https://github.com/devzahirul/kmp-commerce/issues). The CI/CD plan, with the evidence behind it, is in [`docs/roadmap/ci-cd.md`](docs/roadmap/ci-cd.md).

Other planned work:

* the real backend, with consumer-driven contract tests;
* payments (Stripe SDK on each platform);
* push notifications;
* screenshot tests;
* store deployment lanes.
