# ADR-0009: Test-driven development and the testing strategy

- Status: Accepted
- Date: 2026-12-04

## Context
E-commerce bugs cost money (wrong totals, double orders, lost carts). Tests must be fast enough
to run on every change and trustworthy enough to refactor under.

## Decision
- **TDD** for domain, data and ViewModels: a failing test precedes each behaviour (see commit
  history per feature).
- **Shared tests in `commonTest`** run on three runtimes: JVM desktop (fast inner loop),
  Android host JVM, and Kotlin/Native iOS simulator (CI, macOS) — catching platform divergence.
- **Hand-written fakes over mocking frameworks** (`:core:testing`). Fakes implement the real
  interface, so they break at compile time when the interface changes; they also work on
  Kotlin/Native, where Mockito/MockK do not.
- **Pyramid:** ~145 unit/integration tests, Compose UI tests per screen (Compose UI test v2,
  run on the JVM, no emulator), one **end-to-end purchase journey** through the real Koin graph,
  real mock server and real SQLite.
- **Coroutines:** `runTest` + `StandardTestDispatcher` + Turbine; virtual time for debounce,
  never `delay`/`sleep` in tests.

## Alternatives considered
- **MockK** — JVM-only; would force tests out of `commonTest`.
- **Emulator instrumented tests for UI** — 10–50× slower and flaky in CI; the Compose UI test
  APIs are identical on JVM. Device tests are worth adding later for platform integration only.
- **Snapshot/screenshot tests** — valuable for design regressions; deferred until the design is stable.

## Consequences
+ 173 JVM tests run in well under a minute.
+ The E2E test found two real bugs (per-thread in-memory SQLite; purchase controls pushed below
  the fold by an unbounded hero image).
− Fakes need upkeep. Without this strategy: regressions are found by customers.
