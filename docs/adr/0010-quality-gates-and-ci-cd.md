# ADR-0010: Quality gates and CI/CD on GitHub Actions

- Status: Accepted
- Date: 2026-12-04

## Context
Quality that depends on people remembering to run checks decays. Releases built on laptops are
not reproducible.

## Decision
**Quality gates (all fail the build):**
- `allWarningsAsErrors` in every Kotlin compilation.
- **ktlint** (`ktlint_official` style; config in `.editorconfig`, shared with the IDE).
- **detekt 2** with a documented config. Detekt's aggregate `detekt` task does **not** analyse
  KMP source sets (verified: it passed while per-source-set tasks reported 300+ findings), so the
  root build wires all per-source-set tasks into it. Findings were fixed, not baselined.
- **Kover** aggregated coverage, **≥ 85% lines** (currently ~95%); composables excluded because
  they are verified by UI tests and Kover line metrics for Compose lambdas are misleading.
- **Per-module coverage floors** (#42) in `build.gradle.kts`. Each module's `koverVerify` checks its
  own tests' line coverage against a floor:
  - each floor is the value measured in CI, rounded down, capped at 98, with none for `:core:testing`;
  - floors only ratchet up and are never lowered without an ADR;
  - the composable/generated-code exclusions apply to every module as well as the aggregate.

  Own-module coverage is stricter than the aggregate, where other modules' tests count. For example,
  `:core:database` is 35% on its own but is exercised by `:core:data`'s SQLite tests.

  `.github/scripts/coverage_report.py` puts a per-module table, with the delta against `main`'s last
  green run, into the job summary. It uses a read-only token and posts no PR comment.
- Android Lint with `abortOnError` and `checkDependencies`.

**CI (`ci.yml`)** on every PR and push to `main`, four parallel jobs: static analysis; JVM tests +
coverage (summary in the job page); Android lint + debug + **minified release** build (catches R8
breakage before release day); iOS on macOS (native tests, framework link, XcodeGen + xcodebuild).

**One required check: `ci-gate`** (#33). It `needs` every other job, runs with `if: always()`, and
fails if any of them failed or was cancelled; `skipped` passes, which leaves room for path filters (#40).
`.github/scripts/ci-gate.sh` also fails if a job is missing from `needs`, and its tests run in CI.
Why one aggregate check rather than marking each job required:
- renaming a job silently drops its required check;
- a job skipped by a path filter leaves its check pending forever;
- with the default `if: success()`, a failed dependency *skips* the gate, and GitHub counts a skipped
  required check as passing. That is why the gate uses `always()`.

The `main` ruleset requiring `ci-gate` must be applied in the repository settings (tracked in #33).

**Path-aware jobs** (#40). A `changes` job classifies the PR's diff (merge commit vs. its base
parent) with `.github/scripts/changed-areas.sh`:
- docs and repository metadata skip every job;
- `iosApp/` alone runs only iOS;
- anything else runs everything. That includes any unknown path: the classifier is an explicit
  skip-allowlist, so it fails open.

Pushes to `main`, schedules and manual runs always run everything. Workflow-level `paths:` was
rejected because a skipped workflow never reports its required check.
`dorny/paths-filter` was rejected because a 15-line tested script removes a third-party dependency
from the trust chain.

**Test results in the PR** (#41). `.github/scripts/junit_report.py`, which uses only the standard
library, reads Gradle's JUnit XML after the JVM, Android-host and Kotlin/Native test steps:
- the job summary gets per-task counts (tests, passed, failed, skipped, flaky) and every failure
  with its message;
- the failing test line gets an `::error` annotation, resolved from JVM or native stack frames,
  deduplicated across platforms and capped at GitHub's 10 per step;
- a job with **zero** results fails.

**Flaky-test policy:** on CI, `org.gradle.test-retry` retries a failed test once, with
`failOnPassedAfterRetry`. A flake therefore still fails the build, and it is reported as flaky
rather than as a regression. Locally there are no retries. Build scans are not published yet,
because that needs the owner to accept Gradle's terms of use.

**CD** (#49) on `v*.*.*` tags. `release.yml`:
1. checks that the tag's commit is on `main`;
2. calls the reusable, **read-only** `release-build.yml`, which re-verifies and then builds the
   Android APK/AAB (signed if secrets exist), desktop installers on Linux/macOS/Windows and an iOS
   simulator app;
3. a separate `publish` job, the only one with `contents: write`, creates or updates a **draft**
   release (`--clobber` on re-run; pre-release when the version has a suffix).

Version comes from the tag.

**Release dry run.** `release.yml` had never run before this. Its first real tag would have been its
first test, and it would have failed: Compose Desktop validates `packageVersion` while configuring
`:shared`, and `1.0.0-rc.1` is not a valid installer version. So CI's `release-dry-run` job calls the
same `release-build.yml` with no secrets and a `1.0.0-dryrun.<run>` version, which exercises
`DesktopPackageVersion` (semver → numeric installer version). The dry run also showed that macOS
jpackage rejects MAJOR 0 ("The first number in an app-version cannot be zero or negative"), so
**release tags start at v1.0.0**, and a 0.x version now fails early on every OS with that reason. It runs:
- on PRs that touch release inputs (the release workflows, build-logic, the app/packaging build
  files, the setup action, the Gradle wrapper);
- on the scheduled runs and on manual runs;
- not on every merge, because it is a cold 3-OS build.

**Supply-chain hygiene:**
- actions pinned to commit SHAs;
- `permissions: contents: read` by default, write only in the publish job;
- Gradle wrapper validated by `setup-gradle`;
- secrets only via encrypted secrets;
- Dependabot for Gradle and Actions, with a **7-day cooldown** (security updates are exempt);
- Gradle cache written only from `main`.

**Workflow hygiene** (#35):
- Every checkout sets `persist-credentials: false`, so later steps and artifacts can't read the token.
- JDK and Gradle setup live in one composite action, `.github/actions/setup-build`, which is the
  single source of the JDK version.
- A `workflow-lint` job runs on every PR and is gated by `ci-gate`:
  - **actionlint** checks syntax, expressions and shellcheck on `run:` blocks;
  - **zizmor** is a security audit that fails at medium severity or above.
- Neither linter uses a third-party action:
  - actionlint is `go install`ed at an exact version, verified by sum.golang.org;
  - zizmor is pip-installed with `--require-hashes` from `.github/linters/requirements.txt`.
- **Release builds use no caches.** Neither the Gradle cache nor `~/.konan` is restored, because
  a published artifact must not depend on a cache another workflow wrote (zizmor
  `cache-poisoning`). The cost is a cold build per release, which is rare.

## Alternatives considered
- **Bitrise / Codemagic** — strong mobile tooling, but another vendor; GitHub Actions is where the
  code and reviews live, and has macOS runners.
- **Fastlane** — useful when store uploads are added; unnecessary for building artifacts.
- **Running iOS on every job** — macOS minutes cost ~10× Linux; only iOS-specific work runs there.

## Consequences
+ `main` is always releasable; a release is a tag.
− macOS job is the slowest (~15–25 min). If not done: broken builds discovered by the next person.
