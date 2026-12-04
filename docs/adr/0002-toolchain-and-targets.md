# ADR-0002: Toolchain, versions and targets

- Status: Accepted
- Date: 2026-12-04

## Context
KMP moves fast; mismatched Kotlin/Compose/AGP versions are the most common cause of broken KMP
builds. We need a stable, *current* baseline that we have proven builds together.

## Decision
| Component | Version | Why this one |
|---|---|---|
| Kotlin | 2.5.0 | Latest stable; K2 compiler; Compose compiler ships with Kotlin. |
| Compose Multiplatform | 1.13.0 | Latest stable; stable iOS; Navigation 3 + lifecycle multiplatform ports. |
| AGP | 9.5.3 | Required for `com.android.kotlin.multiplatform.library`, the official KMP Android plugin. |
| Gradle | 9.9.3 | Required by AGP 9.5; configuration cache stable. |
| compileSdk | 37.2 (minor API level) | Compose 1.13's AndroidX artifacts declare `minCompileSdk` 37.1. |
| minSdk / targetSdk | 26 / 37 | 26 covers >97% of active devices and gives `java.time` & modern SQLite. |
| JDK | 21 to build, bytecode 17 | Gradle/AGP need 17+; 17 bytecode keeps desktop/Android consumers broad. |

All versions live in **one** file, `gradle/libs.versions.toml`, and Dependabot updates them in
groups (Kotlin+Compose+AGP move together because they are coupled).

Targets: `android`, `jvm("desktop")`, `iosArm64`, `iosSimulatorArm64`. `iosX64` (Intel
simulators) is dropped: Apple no longer ships Intel Macs, and each extra native target adds
~minutes to every CI build.

The Android app is a **separate `:androidApp` module**, shared code uses the AGP 9
`com.android.kotlin.multiplatform.library` plugin. This is the structure AGP 9 requires (the
`com.android.application` plugin can no longer be combined with the KMP plugin in one module).

## Alternatives considered
- **Older, "battle-tested" versions (Kotlin 2.1 / AGP 8)** — would need the deprecated
  `com.android.library` + KMP combination that AGP 9 removes; we would migrate within months.
- **`jvmToolchain(17)` with auto-provisioning** — downloads a JDK at build time (network, slow,
  non-hermetic in sandboxed CI). We set bytecode target explicitly instead.
- **Keeping `iosX64`** — pays a CI cost for hardware no developer on the team uses.

## Consequences
+ Current APIs (Navigation 3, state-based text fields, Compose UI test v2) without deprecation debt.
+ `allWarningsAsErrors` is on: deprecations surface as build failures the day they appear.
− Bleeding-edge means occasional ecosystem skew (see ADR-0014). If we did not pin and verify:
  "works on my machine" builds and silent ABI drift between modules.

## Evidence
Each version was resolved from Maven Central / Google Maven on the date above, and a spike
project compiled all four targets before any feature work began. The spike found the
`minCompileSdk 37.1` requirement, which is why compileSdk uses the minor API level DSL.
