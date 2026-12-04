# ADR-0008: Navigation 3 with an app-owned back stack

- Status: Accepted
- Date: 2026-12-04

## Context
We need typed routes, an auth guard (checkout/account require sign-in and resume afterwards),
per-tab history, per-destination ViewModel scoping and state restoration after process death.

## Decision
JetBrains' multiplatform port of **Navigation 3**: the back stack is a plain
`SnapshotStateList<Route>` owned by our `Navigator`; routes are `@Serializable` sealed types.
`Navigator` implements the guard (`Login(next = Checkout)`), tab switching and post-order flow as
plain, unit-tested logic (11 tests, no UI). The stack is saved with a JSON `Saver`.

## Alternatives considered
- **Navigation 2 (navigation-compose)** — library-owned back stack, string/route-based
  callbacks, harder to test guards without a NavController.
- **Voyager / Decompose / Appyx** — capable, but third-party; Nav3 is the official direction.

## Consequences
+ Navigation logic is plain Kotlin under test; the UI just renders the stack.
+ Deep links = construct a stack.
− Nav3 is new; we isolate it in `:core:navigation` so a change of library touches one module.
