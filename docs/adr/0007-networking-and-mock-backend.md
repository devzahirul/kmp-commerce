# ADR-0007: Networking (Ktor) and an in-process mock backend

- Status: Accepted
- Date: 2026-12-04

## Context
No real backend exists yet. The app must still be realistic: latency, failures, auth, stock
limits, server-side pricing, idempotent orders. When the real API arrives, nothing above the
network layer should change.

## Decision
- **Ktor client 3.6** with platform engines (OkHttp / Darwin / Java), `expectSuccess`, JSON via
  kotlinx.serialization, bearer auth, retries **only for idempotent GETs** (retrying a POST
  could double-charge), logging that **redacts `Authorization`**.
- One exception boundary, `apiCall {}`, maps HTTP/IO/serialization failures to `AppError`.
- DTOs are separate from domain models; mappers are tolerant (unknown enum → default) so a new
  server value does not crash old clients.
- **Mock backend = a Ktor `MockEngine`** in `:core:mockbackend` implementing the HTTP contract:
  authentication, catalog search/sort/paging, authoritative pricing, stock enforcement (409),
  promo validation, idempotency keys, configurable latency / failure rate / offline mode.
  Seeded deterministically so tests and demos are reproducible.

## Alternatives considered
- **Fake repositories instead of a fake server** — skips serialization, HTTP status mapping,
  headers, auth: exactly the code most likely to break against a real API.
- **WireMock / json-server / Mockoon** — needs a separate process, unusable on device/iOS.
- **Hardcoded JSON files** — static; cannot model stock, idempotency or failures.

## Consequences
+ Switching to production = bind a real engine + base URL. The full stack is exercised now.
+ The mock *is* an executable API contract the backend team can implement against.
− Contract drift risk once the real API exists → next step is consumer-driven contract tests.
If not done: the networking layer would be untested until integration, where bugs are expensive.
