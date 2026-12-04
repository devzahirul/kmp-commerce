# ADR-0005: Dependency injection with Koin

- Status: Accepted
- Date: 2026-12-04

## Context
We need constructor injection across Android, iOS and desktop, ViewModel scoping per navigation
entry, and the ability to swap the backend (mock vs real) in one place.

## Decision
Koin 4.2 (BOM-managed) with plain constructor injection; classes do **not** know about Koin
(no `KoinComponent` in domain/data). Modules: `coreModule`, `dataModule`, `domainModule`, one per
feature, plus a `platformModule()` (`expect/actual`) for engines and SQL drivers.
**The graph is verified by a test** (`DependencyGraphTest`) that resolves every ViewModel and
repository — compensating for Koin's runtime resolution.

## Alternatives considered
| Option | Why not (now) |
|---|---|
| **kotlin-inject / Metro** (compile-time) | Compile-time safety is attractive; but KSP/compiler-plugin cost on 4 targets, and Compose-ViewModel integration less mature. Metro is the likely future: our classes use plain constructors so migration is mechanical. |
| **Manual DI** | Fine for 10 classes; at ~40 bindings with scoping, a hand-rolled container is a framework you maintain. |
| **Hilt/Dagger** | Android-only. |

## Consequences
+ Swapping backend = one engine binding (`AppConfig.useMockBackend`).
− Missing bindings fail at runtime — mitigated by the graph test in CI. Without that test, a
  missing binding would crash on first navigation to a screen, in production.
