# ADR-0003: Modularization and convention plugins

- Status: Accepted
- Date: 2026-12-04

## Context
A single-module KMP app compiles everything for 4 targets on every change, has no enforced
boundaries, and lets any screen reach into any database class.

## Decision
```
:androidApp            Android entry point (Application, Activity, R8 config)
:shared                Composition root: Koin graph, App() shell, iOS framework, desktop main
:feature:{auth,catalog,cart,checkout,orders}   UI + ViewModels, depend on :core:domain only
:core:domain           Use cases, repository interfaces, pricing, validation (pure Kotlin)
:core:data             Repository implementations (network + database)
:core:network          Ktor client, DTOs, mappers, typed error mapping
:core:mockbackend      In-process fake server (Ktor MockEngine)
:core:database         SQLDelight schema + platform drivers
:core:model            Domain types (Money, Product, Cart, Order...)
:core:common           AppResult/AppError, dispatchers, id generation
:core:designsystem     Theme + reusable components
:core:navigation       Routes, Navigator, auth guard
:core:testing          Fakes, test data builders, test helpers
```
Rules: features never depend on `:core:data`/`:core:network`; features do not depend on each
other except where declared (checkout reuses cart's price table). Only `:shared` sees everything.

Build configuration lives in **convention plugins** (`build-logic/`): `commerce.kmp.library`,
`commerce.kmp.compose`, `commerce.kmp.feature`, `commerce.android.application`. A feature
module's build file is ~10 lines.

## Alternatives considered
- **Single module** — fastest to start, but no compile avoidance and no boundaries.
- **`subprojects {}` / `allprojects {}` in root** — cross-project configuration breaks
  configuration-cache isolation and hides where config comes from.
- **Module per layer only (data/domain/ui)** — features become entangled inside the UI module.

## Consequences
+ Changing a feature recompiles that feature and `:shared`, not the world.
+ Dependency rules are enforced by the compiler (a feature literally cannot import a DAO).
+ Domain is testable without Android, iOS or Compose.
− More modules = more Gradle configuration time (mitigated by configuration cache).
  If not done: a "big ball of mud" where every change risks every screen.
