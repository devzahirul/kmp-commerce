# ADR-0011: Money as integer minor units; pricing in the domain

- Status: Accepted
- Date: 2026-12-04

## Context
`0.1 + 0.2 != 0.3` in floating point. Rounding errors in totals are a classic, costly bug, and
there is no `BigDecimal` in Kotlin common code.

## Decision
`Money(amountMinor: Long, currency: Currency)` — cents for USD, yen for JPY (per-currency
fraction digits). Arithmetic is overflow-checked; mixing currencies throws; percentages use
basis points with half-up rounding. Formatting is centralised. `PriceCalculator` is a pure
domain function (free shipping threshold, shipping method, promo, 8% tax on discounted goods),
shared by the client preview and the mock server, and tested exhaustively.

## Alternatives considered
- **Double** — rounding errors.
- **A BigDecimal library (ionspin)** — works, but heavier than needed for add/multiply/percent.

## Consequences
+ Totals are exact and identical on all platforms and the server.
− Must convert at the API boundary (amounts travel as minor units, which is also what Stripe does).
