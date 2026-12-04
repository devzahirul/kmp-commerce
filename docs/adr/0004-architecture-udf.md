# ADR-0004: Clean architecture with unidirectional data flow (MVI-style ViewModels)

- Status: Accepted
- Date: 2026-12-04

## Context
Screens must survive configuration changes, process death and slow networks, and be testable
without a device.

## Decision
- **Layers:** UI → ViewModel → use case / repository interface (domain) ← implementation (data).
- **UDF:** each ViewModel exposes one `StateFlow<UiState>` (immutable data class) and one entry
  point `onAction(Action)` where `Action` is a sealed interface. The UI is a pure function of state.
- **One-off events are state**, not `Channel`s/`SharedFlow`s (e.g. `placedOrderId: OrderId?`,
  consumed by an explicit action). Google's guidance since 2022; events in channels can be lost
  when the collector is not active (rotation, backgrounding).
- **Typed errors:** repositories return `AppResult<T>` with a sealed `AppError`; no exceptions
  cross layer boundaries (`CancellationException` is always rethrown).
- **Server is authoritative** for prices and stock; the client computes a preview with the same
  `PriceCalculator` so UI and server agree (tested both sides).
- Composables are split into `XxxRoute` (wires ViewModel) and `XxxScreen` (stateless, previewable,
  UI-testable with plain state).

## Alternatives considered
- **MVVM with many exposed flows** — inconsistent intermediate states (loading=false but data old).
- **Redux-style global store** — global coupling, every screen recomposes on unrelated changes.
- **Exceptions for errors** — invisible in signatures; easy to forget, crashes in production.
- **Decompose / Voyager / Circuit** — capable, but a 3rd-party lifecycle model; JetBrains now ships
  official lifecycle-viewmodel + navigation3 for all targets.

## Consequences
+ Every screen's behaviour is unit-testable: send actions, assert states (Turbine).
+ Impossible states are hard to express.
− Some boilerplate per screen (state class, action interface). If not done: state scattered
  across mutable fields, race conditions (we caught a real one: rapid "+" taps losing updates,
  fixed with a `Mutex` and `adjust(delta)` that reads persisted quantity).
