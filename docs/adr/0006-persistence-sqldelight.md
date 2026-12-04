# ADR-0006: Persistence with SQLDelight

- Status: Accepted
- Date: 2026-12-04

## Context
The cart must survive process death and app restarts on all platforms and be observable
(badge count updates everywhere). Catalog's first page is cached for offline start.

## Decision
SQLDelight 2.4: schema written in SQL (`.sq`), type-safe Kotlin generated, `Flow` via
coroutines extensions, `verifyMigrations = true` so schema changes without a migration fail
the build. Upserts use `INSERT OR REPLACE` + `COALESCE` rather than `ON CONFLICT DO UPDATE`
because minSdk 26 ships SQLite 3.18 (UPSERT needs 3.24).

## Alternatives considered
- **Room KMP** — now multiplatform and viable; chose SQLDelight for SQL-first schema review,
  mature native driver, and no KSP on 4 targets. A reasonable team could pick Room.
- **DataStore / key-value** — no queries, no relational integrity.
- **Realm Kotlin** — deprecated by MongoDB (Atlas Device SDK end-of-life).

## Consequences
+ SQL is reviewed as SQL; migrations are verified at build time.
+ Tests run against real SQLite in memory (no mocking the DB).
− Discovered: `JdbcSqliteDriver.IN_MEMORY` is **per-thread**, so with coroutine dispatchers each
  thread saw an empty DB. The E2E test exposed it; fixed with a uniquely-named shared-cache
  in-memory DB, covered by `JvmSqlDriverFactoryTest`.
